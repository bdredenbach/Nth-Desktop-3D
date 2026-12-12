// Only the aggregate call count enters Durable Object storage. No request data is logged.
export class WeatherBudget {
  constructor(ctx) {
    this.kv = ctx.storage.kv;
  }

  async fetch() {
    // Synchronous storage keeps the read, limit check and increment together.
    // 3,000 calls per UTC day leaves headroom under 100,000 per month.
    const day = new Date().toISOString().slice(0, 10);
    const last = this.kv.get("usage");
    const used = last?.day === day ? last.used : 0;
    if (used >= 3000) return new Response(null, {status: 429});
    this.kv.put("usage", {day, used: used + 1});
    return new Response(null, {status: 204});
  }
}

function reply(body, status = 200) {
  return Response.json(body, {status, headers: {"Cache-Control": "no-store"}});
}

async function lookup(env, method, query) {
  const budget = env.BUDGET.getByName("provider");
  const permit = await budget.fetch("https://budget.internal/claim", {method: "POST"});
  if (!permit.ok) return reply({error: "limit"}, 429);
  const url = new URL("https://api.weatherapi.com/v1/" + method + ".json");
  url.searchParams.set("key", env.WEATHERAPI_KEY);
  url.searchParams.set("q", query);
  const result = await fetch(url, {
    redirect: "manual", cache: "no-store", signal: AbortSignal.timeout(6000),
    headers: {"Accept": "application/json"}
  });
  const data = await result.json();
  if (data?.error?.code === 1006) return reply({error: "unknown_city"});
  if (data?.error?.code === 2007 || result.status === 429) return reply({error: "limit"}, 429);
  if (!result.ok || data?.error) return reply({error: "unavailable"}, 503);
  return data;
}

function placeQuery(place) {
  if (!place || typeof place !== "object" || Array.isArray(place)) return null;
  const fields = Object.keys(place).length;
  if (fields === 2 && Number.isFinite(place.lat) && Number.isFinite(place.lon)
      && Math.abs(place.lat) <= 90 && Math.abs(place.lon) <= 180) {
    return {q: place.lat.toFixed(2) + "," + place.lon.toFixed(2)};
  }
  if (fields !== 1 || typeof place.city !== "string" || place.city.length > 100) return null;
  const [city, ...qualifiers] = place.city.split(",").map(s => s.trim());
  if (!/\p{L}/u.test(city) || qualifiers.length > 2 ||
      [city,...qualifiers].some(s => !/^[\p{L}\p{M}\p{N} .'’–-]+$/u.test(s))) return null;
  return {q: city, qualifiers};
}

function matches(candidate, qualifiers) {
  const country = candidate.country.toLowerCase();
  const parts = new Set([country, candidate.region.toLowerCase()]);
  if (country.startsWith("united states")) {
    parts.add("us");
    parts.add("usa");
    parts.add("united states");
  }
  if (country === "united kingdom") {
    parts.add("gb");
    parts.add("uk");
  }
  return qualifiers.every(part => parts.has(part.toLowerCase()));
}

async function current(env, place) {
  let query = place.q;
  if (place.qualifiers?.length) {
    const choices = await lookup(env, "search", query);
    if (choices instanceof Response) return choices;
    const match = choices.find(item => Number.isSafeInteger(item.id) && matches(item, place.qualifiers));
    if (!match) return reply({error: "unknown_city"});
    query = "id:" + match.id;
  }
  const data = await lookup(env, "current", query);
  if (data instanceof Response) return data;
  const {location, current} = data;
  if (!Number.isFinite(current.temp_c) || !Number.isSafeInteger(current.last_updated_epoch)
      || !current.condition.text || !location.tz_id || !location.name) {
    return reply({error: "unavailable"}, 503);
  }
  const name = [location.name, location.region, location.country].filter(Boolean);
  return reply({
    name: place.qualifiers ? [...new Set(name)].join(", ") : "Your approximate location",
    zone: location.tz_id,
    time: current.last_updated_epoch,
    temp: current.temp_c,
    condition: current.condition.text,
    source: "WeatherAPI.com"
  });
}

async function readPlace(request) {
  const reader = request.body?.getReader();
  if (!reader) return null;
  const buffer = new Uint8Array(1024);
  let length = 0;
  for (;;) {
    const {done, value} = await reader.read();
    if (done) break;
    if (length + value.length > buffer.length) {
      await reader.cancel();
      return null;
    }
    buffer.set(value, length);
    length += value.length;
  }
  return placeQuery(JSON.parse(new TextDecoder().decode(buffer.subarray(0, length))));
}

export default {
  async fetch(request, env) {
    const url = new URL(request.url);
    if (url.pathname !== "/v1/weather" || url.search) return reply({error: "path"}, 404);
    if (request.method !== "POST") return reply({error: "method"}, 405);
    if (!env.WEATHERAPI_KEY) return reply({error: "inactive"}, 503);
    if (request.headers.get("Content-Type")?.split(";")[0] !== "application/json")
      return reply({error: "type"}, 415);
    const size = Number(request.headers.get("Content-Length"));
    if (!Number.isInteger(size) || size > 1024) return reply({error: "size"}, 413);
    try {
      const limit = await env.REQUESTS.limit({key: request.headers.get("CF-Connecting-IP") || "unknown"});
      if (!limit.success) return reply({error: "limit"}, 429);
      const place = await readPlace(request).catch(() => null);
      if (!place) return reply({error: "place"}, 400);
      return await current(env, place);
    } catch {
      // Upstream errors can contain the query URL, including credentials.
      return reply({error: "unavailable"}, 503);
    }
  }
};

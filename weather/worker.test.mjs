import { test } from "node:test";
import assert from "node:assert/strict";
import worker, { WeatherBudget } from "./worker.mjs";

function fixture(t) {
  const kv = new Map();
  const budget = new WeatherBudget({storage: {kv: {get: k => kv.get(k), put: (k,v) => kv.set(k,v)}}});
  const env = {
    PROVIDER: {},
    BUDGET: {getByName: () => budget},
    REQUESTS: {limit: async () => ({success: true})}
  };
  const calls = [];
  t.mock.method(globalThis, "fetch", () => assert.fail("Direct upstream request"));
  env.PROVIDER.lookup = async (method, query) => {
    calls.push(query);
    if (method === "search") return [
      {id: 1, name: "Buffalo", region: "Minnesota", country: "United States of America"},
      {id: 2, name: "Buffalo", region: "New York", country: "United States of America"}
    ];
    assert.equal(method, "current");
    if (query === "Unknown") return {error: "unknown_city"};
    if (query === "Inactive") return {error: "inactive"};
    if (query === "Busy") return {error: "limit"};
    if (query === "Error") throw Error("private diagnostic");
    return {
      location: {name: "Buffalo", region: "New York", country: "USA", tz_id: "America/New_York"},
      current: {temp_c: 10, condition: {text: "Partly cloudy"}, last_updated_epoch: 1794968700}
    };
  };
  async function send(input) {
    const body = JSON.stringify(input);
    const headers = {"Content-Type": "application/json", "Content-Length": String(Buffer.byteLength(body))};
    return worker.fetch(new Request("https://fixture.invalid/v1/weather", {method: "POST", body, headers}), env);
  }
  return {env, calls, send, kv};
}

test("city qualifiers select the correct provider ID and count both calls", async t => {
  const {send, calls, kv} = fixture(t);
  const data = await (await send({city: "Buffalo, New York"})).json();
  assert.deepEqual(calls, ["Buffalo", "id:2"]);
  assert.equal(data.name, "Buffalo, New York, USA");
  assert.equal(data.source, "WeatherAPI.com");
  assert.equal(kv.get("usage").used, 2);
  assert.equal((await (await send({city: "Buffalo, Ontario"})).json()).error, "unknown_city");
});

test("only rounded coordinates reach weather and the nearby response omits the city", async t => {
  const {send, calls} = fixture(t);
  const data = await (await send({lat: 42.881, lon: -78.8751})).json();
  assert.deepEqual(calls, ["42.88,-78.88"]);
  assert.equal(data.name, "Your approximate location");
  assert.equal(data.condition, "Partly cloudy");
  assert.equal(data.temp, 10);
});

test("bad input and missing binding make zero upstream calls", async t => {
  const {send, env, calls} = fixture(t);
  for (const input of [{city:"auto:ip"}, {city:"London",chat:"x"}, {lat:91,lon:1}, {city:"1.2.3.4"}]) {
    assert.equal((await send(input)).status, 400);
  }
  delete env.PROVIDER;
  assert.equal((await send({city:"London"})).status, 503);
  assert.equal(calls.length, 0);
});

test("provider errors do not echo credentials and quota stops before an extra lookup", async t => {
  const {send, kv, calls, env} = fixture(t);
  assert.equal((await (await send({city:"Unknown"})).json()).error, "unknown_city");
  const error = await send({city:"Error"});
  assert.equal(error.status, 503);
  assert.ok(!(await error.text()).includes("private diagnostic"));
  kv.get("usage").used = 2999;
  const statuses = await Promise.all([1,2].map(async () => (await send({city:"Paris"})).status));
  assert.deepEqual(statuses.sort(), [200,429]);
  assert.equal(calls.length, 3);
  kv.get("usage").day = "2000-01-01";
  assert.equal((await send({city:"Paris"})).status, 200);
  env.REQUESTS.limit = async () => ({success:false});
  assert.equal((await send({city:"Paris"})).status, 429);
  assert.equal(kv.get("usage").used, 1);
});

test("private provider errors remain bounded and count toward the daily cap", async t => {
  const {send, kv} = fixture(t);
  for (const [city, code, error] of [["Inactive", 503, "inactive"], ["Busy", 429, "limit"]]) {
    const res = await send({city});
    assert.equal(res.status, code);
    assert.deepEqual(await res.json(), {error});
    assert.equal(res.headers.get("Cache-Control"), "no-store");
  }
  assert.equal(kv.get("usage").used, 2);
});

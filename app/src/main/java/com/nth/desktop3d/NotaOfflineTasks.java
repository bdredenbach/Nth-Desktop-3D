package com.nth.desktop3d;

import java.math.BigDecimal;
import java.math.MathContext;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

final class NotaOfflineTasks {
    private static final MathContext PRECISION = MathContext.DECIMAL128;
    private static final String NUMBER = "(-?(?:[0-9]+(?:\\.[0-9]+)?|\\.[0-9]+))";
    private static final String UNIT = "(seconds?|minutes?|hours?|days?|weeks?)";
    private static final Pattern CONVERT = Pattern.compile("(?:convert )?" + NUMBER + " " + UNIT + " (?:in|into|to) " + UNIT);
    private static final Pattern HOW_MANY = Pattern.compile("how many " + UNIT + " (?:are )?in " + NUMBER + " " + UNIT);
    private static final Pattern PERCENT = Pattern.compile(NUMBER + "\\s*(?:%|percent) of " + NUMBER);
    private static final Pattern EXCERPT = Pattern.compile("(?is)^(?:please |can you |could you )?(summari[sz]e|shorten)(?: (?:this|the following)(?: (?:text|paragraph|passage))?)?\\s*[:\\n]\\s*(.+)$");
    private NotaOfflineTasks() {}

    static String excerpt(String request) {
        Matcher rewrite = Pattern.compile("(?is)^(?:please |can you |could you )?rewrite(?: (?:this|the following)(?: text)?)?\\s*[:\\n]\\s*(.+)$").matcher(request.trim());
        if (rewrite.matches()) return lightEdit(rewrite.group(1));
        Matcher m = EXCERPT.matcher(request.trim());
        return m.matches() ? excerpt(m.group(2), m.group(1).equalsIgnoreCase("shorten")) : null;
    }

    static String excerpt(String body, boolean shortForm) {
        String text = body.trim().replaceFirst("(?i)^text:\\s*", "");
        if (text.isEmpty()) return "Paste the text you’d like to shorten.";
        String[] sentences = text.split("(?<=[.!?])\\s+|\\n+");
        String first = sentences[0];
        String selected = !shortForm && sentences.length > 2 ? first + " " + sentences[1] : first;
        if (selected.length() > 350) {
            int cut = selected.lastIndexOf(' ', 347);
            selected = selected.substring(0, cut > 0 ? cut : 347) + "…";
        }
        return selected.equals(text) ? "Your text is already brief:\n" + text : "Short excerpt:\n" + selected;
    }

    static String lightEdit(String input) {
        String body = input.trim().replaceFirst("(?i)^text:\\s*", "");
        String edited = body.replaceAll("[ \\t]{2,}", " ").replaceAll(" +([,.;!?])", "$1")
            .replaceAll("(?i)\\bin order to\\b", "to").replaceAll("(?i)\\bat this point in time\\b", "now");
        if (edited.isEmpty()) return "Paste the text you’d like me to edit.";
        edited = Character.toUpperCase(edited.charAt(0)) + edited.substring(1);
        return edited.equals(body) ? "I found no simple wording or spacing edits. For a rewrite in a different tone, enable Cloud questions." : "Light edit:\n" + edited;
    }

    static String calculate(String request) {
        if (request.length() > 180) return null;
        String q = request.toLowerCase(Locale.ROOT).trim().replace('’', '\'').replaceAll("[?!.]+$", "")
            .replaceFirst("^(?:(?:please |can you )?calculate |what(?: is|'s) |how much is )", "").trim().replaceAll("\\s+", " ");
        Matcher m = CONVERT.matcher(q);
        if (m.matches()) return convert(m.group(1), m.group(2), m.group(3));
        m = HOW_MANY.matcher(q);
        if (m.matches()) return convert(m.group(2), m.group(3), m.group(1));
        m = PERCENT.matcher(q);
        if (m.matches()) {
            BigDecimal result = new BigDecimal(m.group(1)).multiply(new BigDecimal(m.group(2))).movePointLeft(2);
            return q + " = " + format(result);
        }
        String expression = q.replaceFirst("^divide (.+) by (.+)$", "$1 / $2")
            .replaceAll("\\b(times|multiplied by)\\b|×", "*").replaceAll("\\bdivided by\\b|÷", "/")
            .replaceAll("\\bplus\\b", "+").replaceAll("\\bminus\\b|−", "-");
        if (!expression.matches("[0-9.()+*/ +\\-]+") || !expression.matches(".*[+*/-].*")) return null;
        try {
            Arithmetic parser = new Arithmetic(expression);
            BigDecimal result = parser.sum();
            return parser.end() ? q + " = " + format(result) : null;
        } catch (ArithmeticException zero) {
            return "Division by zero is undefined.";
        } catch (IllegalArgumentException unsupported) {
            return null;
        }
    }

    private static String convert(String amount, String from, String to) {
        BigDecimal result = new BigDecimal(amount).multiply(BigDecimal.valueOf(seconds(from)))
            .divide(BigDecimal.valueOf(seconds(to)), PRECISION);
        String unit = to.replaceFirst("s$", "");
        return amount + " " + from + " = " + format(result) + " " + unit + (result.abs().compareTo(BigDecimal.ONE) == 0 ? "" : "s");
    }

    private static long seconds(String unit) {
        switch (unit.replaceFirst("s$", "")) {
            case "week": return 604800;
            case "day": return 86400;
            case "hour": return 3600;
            case "minute": return 60;
            default: return 1;
        }
    }

    private static String format(BigDecimal n) { return n.stripTrailingZeros().toPlainString(); }

    private static final class Arithmetic {
        final String text;
        int at;
        Arithmetic(String text) { this.text = text; }
        void spaces() { while (at < text.length() && text.charAt(at) == ' ') at++; }
        boolean end() { spaces(); return at == text.length(); }
        boolean take(char c) {
            spaces();
            if (at >= text.length() || text.charAt(at) != c) return false;
            at++;
            return true;
        }
        BigDecimal sum() {
            BigDecimal n = product();
            while (true) {
                if (take('+')) n = n.add(product());
                else if (take('-')) n = n.subtract(product());
                else return n;
            }
        }
        BigDecimal product() {
            BigDecimal n = value();
            while (true) {
                if (take('*')) n = n.multiply(value());
                else if (take('/')) n = n.divide(value(), PRECISION);
                else return n;
            }
        }
        BigDecimal value() {
            if (take('-')) return value().negate();
            if (take('+')) return value();
            if (take('(')) {
                BigDecimal n = sum();
                if (!take(')')) throw new IllegalArgumentException();
                return n;
            }
            int start = at;
            while (at < text.length() && (Character.isDigit(text.charAt(at)) || text.charAt(at) == '.')) at++;
            return new BigDecimal(text.substring(start, at));
        }
    }
}

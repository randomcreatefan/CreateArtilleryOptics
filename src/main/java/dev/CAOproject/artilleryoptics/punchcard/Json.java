// Artillery Optics: hobby Minecraft 1.20.1 (Fabric) mod, addon for Create Big Cannons.
// Cannons, targets, probes and firing solutions here are in-game blocks, entities and coordinates only.
package dev.CAOproject.artilleryoptics.punchcard;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * A small strict JSON reader and writer, so the card format has no dependency and can be unit-tested without Minecraft or Gson.
 * Values are Map (object, insertion ordered), List, String, Double (every number), Boolean and null. Nesting is limited to 16 levels.
 */
public final class Json {
    private static final int MAX_DEPTH = 16;

    public static final class JsonException extends Exception {
        public JsonException(String message) { super(message); }
    }

    private final String text;
    private int pos;

    private Json(String text) { this.text = text; }

    public static Object parse(String text) throws JsonException {
        Json p = new Json(text);
        p.skip();
        Object value = p.value(0);
        p.skip();
        if (p.pos != text.length()) throw p.error("unexpected text after the value");
        return value;
    }

    private JsonException error(String why) { return new JsonException(why + " at character " + pos); }

    private void skip() {
        while (pos < text.length() && " \t\r\n".indexOf(text.charAt(pos)) >= 0) pos++;
    }

    private Object value(int depth) throws JsonException {
        if (depth > MAX_DEPTH) throw error("nesting too deep");
        if (pos >= text.length()) throw error("unexpected end");
        char c = text.charAt(pos);
        if (c == '{') return object(depth);
        if (c == '[') return array(depth);
        if (c == '"') return string();
        if (text.startsWith("true", pos)) { pos += 4; return Boolean.TRUE; }
        if (text.startsWith("false", pos)) { pos += 5; return Boolean.FALSE; }
        if (text.startsWith("null", pos)) { pos += 4; return null; }
        return number();
    }

    private Map<String, Object> object(int depth) throws JsonException {
        Map<String, Object> map = new LinkedHashMap<>();
        pos++;
        skip();
        if (pos < text.length() && text.charAt(pos) == '}') { pos++; return map; }
        while (true) {
            skip();
            if (pos >= text.length() || text.charAt(pos) != '"') throw error("expected a key");
            String key = string();
            skip();
            if (pos >= text.length() || text.charAt(pos) != ':') throw error("expected ':'");
            pos++;
            skip();
            map.put(key, value(depth + 1));
            skip();
            if (pos >= text.length()) throw error("unexpected end");
            char c = text.charAt(pos++);
            if (c == '}') return map;
            if (c != ',') throw error("expected ',' or '}'");
        }
    }

    private List<Object> array(int depth) throws JsonException {
        List<Object> list = new ArrayList<>();
        pos++;
        skip();
        if (pos < text.length() && text.charAt(pos) == ']') { pos++; return list; }
        while (true) {
            skip();
            list.add(value(depth + 1));
            skip();
            if (pos >= text.length()) throw error("unexpected end");
            char c = text.charAt(pos++);
            if (c == ']') return list;
            if (c != ',') throw error("expected ',' or ']'");
        }
    }

    private String string() throws JsonException {
        StringBuilder sb = new StringBuilder();
        pos++;
        while (true) {
            if (pos >= text.length()) throw error("unterminated string");
            char c = text.charAt(pos++);
            if (c == '"') return sb.toString();
            if (c < 0x20) throw error("control character in string");
            if (c != '\\') { sb.append(c); continue; }
            if (pos >= text.length()) throw error("unterminated escape");
            char e = text.charAt(pos++);
            switch (e) {
                case '"' -> sb.append('"');
                case '\\' -> sb.append('\\');
                case '/' -> sb.append('/');
                case 'b' -> sb.append('\b');
                case 'f' -> sb.append('\f');
                case 'n' -> sb.append('\n');
                case 'r' -> sb.append('\r');
                case 't' -> sb.append('\t');
                case 'u' -> {
                    if (pos + 4 > text.length()) throw error("short unicode escape");
                    try { sb.append((char) Integer.parseInt(text.substring(pos, pos + 4), 16)); }
                    catch (NumberFormatException ex) { throw error("bad unicode escape"); }
                    pos += 4;
                }
                default -> throw error("bad escape");
            }
        }
    }

    private Double number() throws JsonException {
        int start = pos;
        while (pos < text.length() && "+-0123456789.eE".indexOf(text.charAt(pos)) >= 0) pos++;
        if (start == pos) throw error("unexpected character");
        try {
            double v = Double.parseDouble(text.substring(start, pos));
            if (!Double.isFinite(v)) throw error("number out of range");
            return v;
        } catch (NumberFormatException ex) {
            pos = start;
            throw error("bad number");
        }
    }

    // ------------------------------------------------------------------ writing

    public static String write(Object value) {
        StringBuilder sb = new StringBuilder();
        write(sb, value, 0);
        return sb.append('\n').toString();
    }

    private static void indent(StringBuilder sb, int level) {
        for (int i = 0; i < level; i++) sb.append("  ");
    }

    @SuppressWarnings("unchecked")
    private static void write(StringBuilder sb, Object value, int level) {
        if (value == null) sb.append("null");
        else if (value instanceof String s) quote(sb, s);
        else if (value instanceof Boolean b) sb.append(b);
        else if (value instanceof Number n) {
            double d = n.doubleValue();
            if (d == Math.rint(d) && Math.abs(d) < 1.0e15) sb.append((long) d);
            else sb.append(d);
        } else if (value instanceof Map<?, ?> m) {
            if (m.isEmpty()) { sb.append("{}"); return; }
            sb.append("{\n");
            int i = 0;
            for (Map.Entry<String, Object> e : ((Map<String, Object>) m).entrySet()) {
                indent(sb, level + 1);
                quote(sb, e.getKey());
                sb.append(": ");
                write(sb, e.getValue(), level + 1);
                sb.append(++i < m.size() ? ",\n" : "\n");
            }
            indent(sb, level);
            sb.append('}');
        } else if (value instanceof List<?> l) {
            if (l.isEmpty()) { sb.append("[]"); return; }
            sb.append("[\n");
            for (int i = 0; i < l.size(); i++) {
                indent(sb, level + 1);
                write(sb, l.get(i), level + 1);
                sb.append(i + 1 < l.size() ? ",\n" : "\n");
            }
            indent(sb, level);
            sb.append(']');
        } else throw new IllegalArgumentException("cannot write " + value.getClass());
    }

    private static void quote(StringBuilder sb, String s) {
        sb.append('"');
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '"' -> sb.append("\\\"");
                case '\\' -> sb.append("\\\\");
                case '\n' -> sb.append("\\n");
                case '\r' -> sb.append("\\r");
                case '\t' -> sb.append("\\t");
                default -> { if (c < 0x20) sb.append(String.format("\\u%04x", (int) c)); else sb.append(c); }
            }
        }
        sb.append('"');
    }
}

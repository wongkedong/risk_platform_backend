package com.jxrisk.app.features.performance.report;

import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Whitelist HTML sanitizer for report panel and report history {@code CONTENT}
 * (HTML stored in {@code longtext} columns). Dangerous elements ({@code script},
 * {@code iframe}, {@code object}, {@code embed}, {@code style}, {@code svg}, ...),
 * event handler attributes ({@code on*}) and {@code javascript:} / {@code vbscript:} /
 * {@code data:} URL protocols are stripped. Unknown tags are removed while keeping
 * their inner text; safe structural tags such as {@code <p>} are preserved.
 */
public final class HtmlSanitizer {

    private static final Set<String> ALLOWED_TAGS = Set.of(
            "p", "div", "span", "br", "hr", "b", "strong", "i", "em", "u", "s", "strike",
            "del", "ins", "sub", "sup", "mark", "small", "big", "a", "img",
            "ul", "ol", "li", "dl", "dt", "dd",
            "table", "thead", "tbody", "tfoot", "tr", "td", "th", "caption", "colgroup", "col",
            "h1", "h2", "h3", "h4", "h5", "h6",
            "blockquote", "pre", "code", "kbd", "samp", "var",
            "section", "article", "header", "footer", "aside", "nav", "main",
            "figure", "figcaption", "center", "details", "summary");

    private static final Set<String> DROP_CONTENT_TAGS = Set.of(
            "script", "style", "iframe", "frame", "frameset", "object", "embed", "applet",
            "svg", "math", "noscript", "template", "textarea", "title", "xmp", "plaintext",
            "audio", "video", "source", "track", "canvas", "head", "meta", "link", "base");

    private static final Set<String> VOID_TAGS = Set.of("br", "hr", "img", "col");

    private static final Map<String, Set<String>> TAG_ATTRIBUTES = Map.of(
            "a", Set.of("href", "title", "target", "rel", "class", "id"),
            "img", Set.of("src", "alt", "title", "width", "height", "class", "id"),
            "td", Set.of("colspan", "rowspan", "align", "valign", "width", "height", "class", "id", "title"),
            "th", Set.of("colspan", "rowspan", "align", "valign", "width", "height", "class", "id", "title"),
            "tr", Set.of("align", "valign", "height", "class", "id", "title"),
            "table", Set.of("border", "cellpadding", "cellspacing", "width", "class", "id", "title"),
            "col", Set.of("span", "width", "class", "id"),
            "colgroup", Set.of("span", "width", "class", "id"));

    private static final Set<String> GLOBAL_ATTRIBUTES = Set.of("class", "id", "title", "align");

    private static final Set<String> URL_ATTRIBUTES = Set.of("href", "src");

    private HtmlSanitizer() {
    }

    public static String sanitize(String html) {
        if (html == null || html.isEmpty()) {
            return html;
        }
        StringBuilder out = new StringBuilder(html.length());
        int length = html.length();
        int index = 0;
        while (index < length) {
            char ch = html.charAt(index);
            if (ch != '<') {
                out.append(ch);
                index++;
                continue;
            }
            if (html.startsWith("<!--", index)) {
                int commentEnd = html.indexOf("-->", index + 4);
                index = commentEnd < 0 ? length : commentEnd + 3;
                continue;
            }
            if (index + 1 >= length) {
                out.append("&lt;");
                index++;
                continue;
            }
            char next = html.charAt(index + 1);
            boolean tagStart = Character.isLetter(next) || next == '/' || next == '!' || next == '?';
            if (!tagStart) {
                out.append("&lt;");
                index++;
                continue;
            }
            int tagEnd = findTagEnd(html, index + 1);
            if (tagEnd < 0) {
                // Incomplete tag: drop it to avoid leaking unparsed markup.
                break;
            }
            String token = html.substring(index + 1, tagEnd);
            int afterTag = tagEnd + 1;
            index = afterTag;
            ParsedTag parsed = parseTag(token);
            if (parsed.name().isEmpty()) {
                continue;
            }
            if (DROP_CONTENT_TAGS.contains(parsed.name())) {
                if (!parsed.closing()) {
                    index = skipUntilClosingTag(html, index, parsed.name());
                }
                continue;
            }
            if (!ALLOWED_TAGS.contains(parsed.name())) {
                continue;
            }
            if (parsed.closing()) {
                out.append("</").append(parsed.name()).append('>');
                continue;
            }
            StringBuilder tag = new StringBuilder();
            tag.append('<').append(parsed.name());
            for (Map.Entry<String, String> attribute : parsed.attributes().entrySet()) {
                String name = attribute.getKey();
                if (name.startsWith("on") || "style".equals(name) || "srcdoc".equals(name)
                        || "formaction".equals(name) || "xlink:href".equals(name)) {
                    continue;
                }
                if (!isAllowedAttribute(parsed.name(), name)) {
                    continue;
                }
                String value = attribute.getValue();
                if (URL_ATTRIBUTES.contains(name)) {
                    value = sanitizeUrl(value);
                    if (value == null) {
                        continue;
                    }
                }
                tag.append(' ').append(name).append("=\"").append(escapeAttribute(value)).append('"');
            }
            tag.append('>');
            out.append(tag);
            if (parsed.selfClosing() && !VOID_TAGS.contains(parsed.name())
                    && !parsed.name().equals("br") && !parsed.name().equals("img")) {
                // Non-void self-closing tags are normalized to an explicit closing tag.
                out.append("</").append(parsed.name()).append('>');
            }
        }
        return out.toString().trim();
    }

    private static boolean isAllowedAttribute(String tag, String attribute) {
        Set<String> specific = TAG_ATTRIBUTES.get(tag);
        if (specific != null && specific.contains(attribute)) {
            return true;
        }
        return GLOBAL_ATTRIBUTES.contains(attribute);
    }

    private static int findTagEnd(String html, int start) {
        char quote = 0;
        for (int i = start; i < html.length(); i++) {
            char c = html.charAt(i);
            if (quote != 0) {
                if (c == quote) {
                    quote = 0;
                }
            } else if (c == '"' || c == '\'') {
                quote = c;
            } else if (c == '>') {
                return i;
            }
        }
        return -1;
    }

    private static int skipUntilClosingTag(String html, int fromIndex, String tagName) {
        String lower = html.toLowerCase(Locale.ROOT);
        String needle = "</" + tagName;
        int searchFrom = fromIndex;
        while (searchFrom < html.length()) {
            int closeStart = lower.indexOf(needle, searchFrom);
            if (closeStart < 0) {
                // No closing tag: strip the remainder of the element content.
                return html.length();
            }
            int afterName = closeStart + needle.length();
            if (afterName < html.length()) {
                char after = html.charAt(afterName);
                if (after == '>' || Character.isWhitespace(after) || after == '/') {
                    int closeEnd = html.indexOf('>', afterName);
                    return closeEnd < 0 ? html.length() : closeEnd + 1;
                }
            }
            searchFrom = afterName;
        }
        return html.length();
    }

    private static ParsedTag parseTag(String token) {
        String trimmed = token.trim();
        if (trimmed.endsWith("/")) {
            trimmed = trimmed.substring(0, trimmed.length() - 1).trim();
        }
        boolean closing = trimmed.startsWith("/");
        String content = closing ? trimmed.substring(1).trim() : trimmed;
        int nameEnd = 0;
        while (nameEnd < content.length()) {
            char c = content.charAt(nameEnd);
            if (Character.isLetterOrDigit(c) || c == '-' || c == ':' || c == '_') {
                nameEnd++;
            } else {
                break;
            }
        }
        String name = content.substring(0, nameEnd).toLowerCase(Locale.ROOT);
        String remainder = content.substring(nameEnd);
        boolean selfClosing = token.trim().endsWith("/");
        if (name.isEmpty() || closing) {
            return new ParsedTag(name, closing, selfClosing, Map.of());
        }
        Map<String, String> attributes = new java.util.LinkedHashMap<>();
        int i = 0;
        while (i < remainder.length()) {
            while (i < remainder.length() && Character.isWhitespace(remainder.charAt(i))) {
                i++;
            }
            if (i >= remainder.length()) {
                break;
            }
            int nameStart = i;
            while (i < remainder.length()) {
                char c = remainder.charAt(i);
                if (Character.isWhitespace(c) || c == '=' || c == '/' || c == '>') {
                    break;
                }
                i++;
            }
            String attributeName = remainder.substring(nameStart, i).toLowerCase(Locale.ROOT);
            while (i < remainder.length() && Character.isWhitespace(remainder.charAt(i))) {
                i++;
            }
            String value = "";
            if (i < remainder.length() && remainder.charAt(i) == '=') {
                i++;
                while (i < remainder.length() && Character.isWhitespace(remainder.charAt(i))) {
                    i++;
                }
                if (i < remainder.length() && (remainder.charAt(i) == '"' || remainder.charAt(i) == '\'')) {
                    char quote = remainder.charAt(i++);
                    int valueStart = i;
                    while (i < remainder.length() && remainder.charAt(i) != quote) {
                        i++;
                    }
                    value = remainder.substring(valueStart, Math.min(i, remainder.length()));
                    if (i < remainder.length()) {
                        i++;
                    }
                } else {
                    int valueStart = i;
                    while (i < remainder.length() && !Character.isWhitespace(remainder.charAt(i))
                            && remainder.charAt(i) != '>') {
                        i++;
                    }
                    value = remainder.substring(valueStart, i);
                }
            }
            if (!attributeName.isEmpty() && !attributes.containsKey(attributeName)) {
                attributes.put(attributeName, decodeEntities(value));
            }
        }
        return new ParsedTag(name, closing, selfClosing, attributes);
    }

    private static String sanitizeUrl(String raw) {
        if (raw == null) {
            return null;
        }
        String decoded = decodeEntities(raw).trim();
        String normalized = decoded.replaceAll("[\\u0000-\\u001F\\u007F\\s]+", "");
        String lower = normalized.toLowerCase(Locale.ROOT);
        if (lower.startsWith("javascript:") || lower.startsWith("vbscript:")
                || lower.startsWith("data:") || lower.startsWith("file:")) {
            return null;
        }
        int colon = lower.indexOf(':');
        int slash = lower.indexOf('/');
        int query = lower.indexOf('?');
        int hash = lower.indexOf('#');
        int pathStart = firstPositive(slash, query, hash);
        if (colon > 0 && (pathStart < 0 || colon < pathStart)) {
            String scheme = lower.substring(0, colon);
            if (!Set.of("http", "https", "mailto", "tel").contains(scheme)) {
                return null;
            }
        }
        return decoded;
    }

    private static int firstPositive(int... values) {
        int result = -1;
        for (int value : values) {
            if (value >= 0 && (result < 0 || value < result)) {
                result = value;
            }
        }
        return result;
    }

    private static String decodeEntities(String value) {
        if (value == null || value.indexOf('&') < 0) {
            return value;
        }
        StringBuilder out = new StringBuilder(value.length());
        int i = 0;
        while (i < value.length()) {
            char c = value.charAt(i);
            if (c != '&') {
                out.append(c);
                i++;
                continue;
            }
            int semi = value.indexOf(';', i + 1);
            if (semi < 0 || semi - i > 10) {
                out.append(c);
                i++;
                continue;
            }
            String entity = value.substring(i + 1, semi);
            String decoded = null;
            try {
                if (entity.startsWith("#x") || entity.startsWith("#X")) {
                    decoded = new String(Character.toChars(Integer.parseInt(entity.substring(2), 16)));
                } else if (entity.startsWith("#")) {
                    decoded = new String(Character.toChars(Integer.parseInt(entity.substring(1))));
                } else if ("amp".equalsIgnoreCase(entity)) {
                    decoded = "&";
                } else if ("lt".equalsIgnoreCase(entity)) {
                    decoded = "<";
                } else if ("gt".equalsIgnoreCase(entity)) {
                    decoded = ">";
                } else if ("quot".equalsIgnoreCase(entity)) {
                    decoded = "\"";
                } else if ("apos".equalsIgnoreCase(entity) || "nbsp".equalsIgnoreCase(entity)) {
                    decoded = "apos".equalsIgnoreCase(entity) ? "'" : " ";
                }
            } catch (RuntimeException ignored) {
                decoded = null;
            }
            if (decoded == null) {
                out.append(c);
                i++;
            } else {
                out.append(decoded);
                i = semi + 1;
            }
        }
        return out.toString();
    }

    private static String escapeAttribute(String value) {
        if (value == null) {
            return "";
        }
        return value.replace("&", "&amp;")
                .replace("\"", "&quot;")
                .replace("<", "&lt;")
                .replace(">", "&gt;");
    }

    private record ParsedTag(String name, boolean closing, boolean selfClosing,
                             Map<String, String> attributes) {
    }
}

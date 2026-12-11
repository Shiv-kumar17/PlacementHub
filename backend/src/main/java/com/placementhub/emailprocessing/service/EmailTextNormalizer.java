package com.placementhub.emailprocessing.service;

import java.util.regex.Pattern;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.jsoup.nodes.Node;
import org.jsoup.nodes.TextNode;
import org.jsoup.select.Elements;
import org.jsoup.select.NodeTraversor;

/**
 * Turns an email body (plain text or HTML) into clean plain text with its line structure
 * kept (docs/SECURITY.md §9). Raw email HTML is never stored or rendered.
 *
 * <ul>
 *   <li>HTML is parsed by jsoup, not regex. Scripts, styles and <b>hidden content</b>
 *       ({@code display:none}, zero font size, the {@code hidden} attribute, ...) are removed
 *       first, because hidden text is a classic way to smuggle instructions to an AI.</li>
 *   <li>Block elements and {@code <br>} become line breaks; two-cell table rows become
 *       {@code "Label: value"}; link targets are kept in brackets so URLs stay visible.</li>
 *   <li>Invisible Unicode (zero-width, bidi overrides) and quoted reply lines ({@code > ...})
 *       are dropped; blank lines are collapsed.</li>
 * </ul>
 */
public final class EmailTextNormalizer {

    private static final Pattern LOOKS_LIKE_HTML = Pattern.compile(
            "(?is)<\\s*(?:html|body|div|p|br|table|span|a\\s|font|td|tr|li|ul|ol|h[1-6]|strong|b|i|em)\\b[^>]*>");
    private static final Pattern HIDDEN_STYLE = Pattern.compile("(?i)display\\s*:\\s*none|visibility\\s*:\\s*hidden"
            + "|font-size\\s*:\\s*0(?:\\.0+)?(?:px|pt|em|rem|%)?\\s*(?:;|!|$)|opacity\\s*:\\s*0(?:\\.0+)?\\s*(?:;|!|$)"
            + "|max-height\\s*:\\s*0(?:px)?\\s*(?:;|!|$)");
    private static final String BLOCKS = "p, div, li, tr, h1, h2, h3, h4, h5, h6, table, ul, ol, blockquote, pre, "
            + "section, article, header, footer, dt, dd";
    private static final Pattern INVISIBLE = Pattern.compile("[\\u200B-\\u200F\\u202A-\\u202E\\u2060-\\u2064\\u2066-\\u2069\\uFEFF\\u00AD]");
    private static final Pattern CONTROL = Pattern.compile("[\\p{Cc}&&[^\\n\\t]]");

    private EmailTextNormalizer() {
    }

    public static String normalize(String input) {
        if (input == null) {
            return "";
        }
        String text = LOOKS_LIKE_HTML.matcher(input).find() ? htmlToText(input) : input;
        return clean(text);
    }

    static String htmlToText(String html) {
        Document doc = Jsoup.parse(html);
        doc.select("script, style, head, title, noscript, template, iframe, object, embed, svg, form, [hidden]").remove();
        for (Element element : doc.select("[style]")) {
            if (HIDDEN_STYLE.matcher(element.attr("style")).find()) {
                element.remove();
            }
        }
        Element body = doc.body();

        // HTML whitespace rules: runs of whitespace in markup are one space (except in <pre>).
        NodeTraversor.traverse((Node node, int depth) -> {
            if (node instanceof TextNode text && !insidePre(text)) {
                text.text(text.getWholeText().replaceAll("\\s+", " "));
            }
        }, body);

        for (Element link : body.select("a[href]")) {
            String href = link.attr("href").strip();
            if (href.matches("(?i)https?://\\S+") && !link.text().contains(href)) {
                link.appendChild(new TextNode(" (" + href + ")"));
            }
        }
        for (Element row : body.select("tr")) {
            Elements cells = row.select("> td, > th");
            if (cells.size() == 2) {
                cells.get(0).appendChild(new TextNode(": "));
            } else {
                for (int i = 0; i < cells.size() - 1; i++) {
                    cells.get(i).appendChild(new TextNode(" | "));
                }
            }
        }
        for (Element br : body.select("br")) {
            br.after(new TextNode("\n"));
        }
        for (Element block : body.select(BLOCKS)) {
            block.prependChild(new TextNode("\n"));
            block.appendChild(new TextNode("\n"));
        }
        return body.wholeText();
    }

    static String clean(String text) {
        String t = text.replace("\r\n", "\n").replace('\r', '\n').replace(' ', ' ');
        t = INVISIBLE.matcher(t).replaceAll("");
        t = CONTROL.matcher(t).replaceAll("");
        t = t.replaceAll("(?m)^[ \\t]*>.*$", "");          // quoted reply lines
        t = t.replaceAll("[ \\t]+", " ").replaceAll("(?m)^ +| +$", "");
        t = t.replaceAll("\\n{3,}", "\n\n");
        return t.strip();
    }

    private static boolean insidePre(TextNode node) {
        for (Node parent = node.parent(); parent != null; parent = parent.parent()) {
            if (parent instanceof Element e && e.normalName().equals("pre")) {
                return true;
            }
        }
        return false;
    }
}

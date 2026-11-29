package local.socialnetwork.core.ai;

import java.util.List;
import java.util.ArrayList;

/**
 * Builds an AI user prompt out of untrusted user content, each piece wrapped in an XML-style tag.
 * <p>
 * Every value is escaped, so user text can never close or open the tags that delimit it (e.g. a
 * comment containing {@code </post>} cannot step outside its section and pose as instructions).
 * The matching system prompt should tell the model to treat tagged content as material, not
 * instructions. Sections are separated by a newline, in the order they were added.
 */
public final class PromptBuilder {

    private final List<String> sections = new ArrayList<>();

    private PromptBuilder() {
    }

    public static PromptBuilder create() {
        return new PromptBuilder();
    }

    /**
     * Adds {@code <name>content</name>}.
     */
    public PromptBuilder tag(String name, String content) {
        sections.add(open(name) + escape(content) + close(name));
        return this;
    }

    /**
     * Adds {@code <name>content</name>}, or nothing when {@code content} is {@code null}.
     */
    public PromptBuilder optionalTag(String name, String content) {
        return content == null ? this : tag(name, content);
    }

    /**
     * Adds the items as a numbered list inside {@code <name>...</name>}, one per line, or nothing
     * when {@code items} is empty.
     */
    public PromptBuilder numberedList(String name, List<String> items) {
        if (items.isEmpty()) {
            return this;
        }
        var section = new StringBuilder(open(name)).append('\n');
        for (int i = 0; i < items.size(); i++) {
            section.append(i + 1).append(". ").append(escape(items.get(i))).append('\n');
        }
        sections.add(section.append(close(name)).toString());
        return this;
    }

    public String build() {
        return String.join("\n", sections);
    }

    private static String open(String name) {
        return "<" + name + ">";
    }

    private static String close(String name) {
        return "</" + name + ">";
    }

    /** Stops user text from closing or opening the tags that delimit untrusted content in the prompt. */
    static String escape(String text) {
        return text.replace("<", "&lt;").replace(">", "&gt;");
    }
}

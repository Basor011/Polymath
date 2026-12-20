package raf.pp.lang;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Prepoznaje jezik jedne linije bodovanjem. Svako pravilo daje bodove C, Java i Python (tabela RULES);
 * pobeđuju jezici sa najviše bodova. Prazan skup znači "nema dokaza" (npr. "x = 5"), a više jezika
 * znači izjednačenje (npr. "int x = 5;" je i C i Java). O oba slučaja odlučuje PolyLexer.
 * Literali i komentari se pre bodovanja izbacuju iz linije, pa "printf" u stringu ne računa.
 */
public final class LanguageDetector {
    private LanguageDetector() {}

    private record Rule(Pattern pattern, int c, int java, int py) {}

    private static final List<Rule> RULES = new ArrayList<>();

    private static void rule(String regex, int c, int java, int py) {
        RULES.add(new Rule(Pattern.compile(regex), c, java, py));
    }

    private static final Pattern DIRECTIVE =
            Pattern.compile("^#(include|define|undef|ifdef|ifndef|if|else|elif|endif|pragma|error|line|warning)\\b");
    private static final Pattern JAVA_CLASS = Pattern.compile("\\b(class|interface)\\s+[A-Za-z_]\\w*");
    private static final Pattern C_STYLE_HEADER = Pattern.compile("^(if|while|for|switch)\\s*\\(");
    private static final Pattern CASE_OR_DEFAULT = Pattern.compile("^(case|default)\\b.*");
    private static final Pattern PRINT_CALL = Pattern.compile("^print\\s*\\(.*|^print\\s+[\"\\w].*");

    static {
        // ---------------- Python ----------------
        rule("^(def|elif|pass|nonlocal|del|except|raise|global|with|async|await)\\b", 0, 0, 5);
        rule("\\blambda\\b", 0, 0, 4);
        rule("^(if|elif|else|for|while|try|except|finally|with|class|def|match)\\b[^{;]*:$", 0, 0, 4);
        rule("\\b(True|False|None)\\b", 0, 0, 3);
        rule("^from\\s+[\\w.]+\\s+import\\b", 0, 0, 5);
        rule("^import\\s+[\\w.]+(\\s+as\\s+\\w+)?(\\s*,\\s*[\\w.]+(\\s+as\\s+\\w+)?)*$", 0, 0, 4);
        rule("\\b(and|or|not)\\b", 0, 0, 2);
        rule("^for\\s+\\w+(\\s*,\\s*\\w+)*\\s+in\\b", 0, 0, 4);
        rule("\\b(range|isinstance|enumerate|input|len)\\s*\\(", 0, 0, 2);
        rule("\\b(int|float|str|bool|list|dict)\\s*\\(", 0, 0, 2);
        rule("\\bself\\b", 0, 0, 3);
        rule("\\b__\\w+__\\b", 0, 0, 3);
        rule("^@[a-z_][\\w.]*", 0, 0, 3);
        rule("\\*\\*", 0, 0, 2);
        rule(":=", 0, 0, 2);
        rule("\\b[fF][\"']", 0, 0, 3);

        // ---------------- Java ----------------
        rule("\\b(public|private|protected)\\b", 0, 4, 0);
        rule("\\bstatic\\b", 1, 2, 0);
        rule("\\b(final|abstract|synchronized|transient|native|strictfp)\\b", 0, 3, 0);
        rule("\\binterface\\b", 0, 2, 0);
        rule("\\bnew\\s+[A-Za-z_][\\w.]*\\s*[(\\[<]", 0, 3, 0);
        rule("\\bSystem\\s*\\.\\s*(out|err|in|exit|currentTimeMillis|nanoTime)\\b", 0, 5, 0);
        rule("\\bString\\b", 0, 3, 0);
        rule("\\b(Integer|Double|Long|Boolean|Character|Object|List|ArrayList|LinkedList|Map|HashMap|Set|HashSet"
                + "|Scanner|Math|Arrays|Collections|Optional|Thread|Runnable|StringBuilder|Random)\\b", 0, 2, 0);
        rule("\\b\\w*Exception\\b", 0, 2, 0);
        rule("^package\\s+[\\w.]+\\s*;", 0, 5, 0);
        rule("^import\\s+(static\\s+)?[\\w.]+(\\.\\*)?\\s*;", 0, 5, 0);
        rule("\\b(extends|implements|throws|instanceof)\\b", 0, 4, 0);
        rule("\\b(boolean|byte)\\b", 0, 3, 0);
        rule("\\bnull\\b", 0, 2, 0);
        rule("\\bcatch\\s*\\(", 0, 4, 0);
        rule("\\bfinally\\s*\\{", 0, 2, 0);
        rule("\\btry\\s*[{(]", 0, 2, 0);
        rule("[\\w)\\]]\\s+->\\s+\\S", 0, 3, 0);
        rule("\\b[A-Za-z_]\\w*::[A-Za-z_]", 0, 3, 0);
        rule("\\b[A-Z]\\w*\\s*<\\s*([A-Za-z_][\\w<>,?\\s.\\[\\]]*)?>\\s*[\\w(]", 0, 3, 0);
        rule("\\bthis\\s*\\.", 0, 2, 0);
        rule("\\bsuper\\s*[.(]", 0, 2, 0);
        rule("\\b(int|long|double|float|char|short|boolean|byte|String)\\s*\\[\\s*\\]", 0, 3, 0);
        rule("\\.length\\b", 0, 2, 0);
        rule("\\.equals\\s*\\(", 0, 3, 0);
        rule("^for\\s*\\(\\s*(final\\s+)?[\\w<>\\[\\]]+\\s+\\w+\\s*:\\s*", 0, 3, 0);
        rule("^@[A-Z]\\w*", 0, 4, 0);

        // ---------------- C ----------------
        rule("(?<![.\\w])(printf|fprintf|sprintf|snprintf|scanf|sscanf|fscanf|puts|gets|fgets|putchar|getchar"
                + "|malloc|calloc|realloc|free|memcpy|memset|memcmp|strlen|strcpy|strncpy|strcmp|strncmp|strcat"
                + "|fopen|fclose|fread|fwrite|atoi|atof)\\s*\\(", 5, 0, 0);
        rule("\\b(struct|union|typedef)\\b", 4, 0, 0);
        rule("\\bsizeof\\b", 4, 0, 0);
        rule("\\b(unsigned|signed)\\b", 4, 0, 0);
        rule("\\bNULL\\b", 4, 0, 0);
        rule("\\b(extern|register|auto)\\b", 3, 0, 0);
        rule("\\bconst\\b", 2, 0, 0);
        rule("\\b(int|char|float|double|long|short|void|unsigned|FILE)\\s*\\*+\\s*[\\w(]", 4, 0, 0);
        rule("^\\*+\\w+\\s*(=|\\+\\+|--)", 3, 0, 0);
        rule("[(,]\\s*&\\s*[A-Za-z_]", 3, 0, 0);
        rule("[\\w\\])]->[A-Za-z_]", 4, 0, 0);
        rule("\\bint\\s+main\\s*\\(", 5, 0, 0);
        rule("\\bmain\\s*\\(\\s*(void)?\\s*\\)", 3, 0, 0);
        rule("\\bbool\\s+[A-Za-z_]", 3, 0, 0);
        rule("\\bstring\\s+[A-Za-z_]", 3, 0, 0);

        // ---------------- zajedničko za C i Javu ----------------
        rule("\\b(volatile|inline)\\b", 1, 1, 0);
        rule("\\b(int|char|float|double|long|short|void)\\s+\\**\\s*[A-Za-z_]", 2, 2, 0);
        rule("^for\\s*\\([^;]*;[^;]*;", 3, 3, 0);
        rule("\\bswitch\\b", 2, 2, 0);
        rule("^default\\s*:", 3, 3, 0);
        rule("^case\\b.*:", 1, 1, 1);
        rule("\\)\\s*\\{\\s*$", 2, 2, 0);
        rule("^\\}?\\s*else\\b[^:]*$", 2, 2, 0);
        rule("^[{}]\\s*;?$", 2, 2, 0);
        rule("\\bdo\\s*\\{", 2, 2, 0);
        rule("\\benum\\b", 1, 1, 0);
        rule("\\b(true|false)\\b", 1, 1, 0);
    }

    /** Skup jezika sa najviše bodova; prazan ako nema nikakvih dokaza. */
    public static Set<Lang> detect(String line) {
        int[] s = scores(line);
        int max = Math.max(s[0], Math.max(s[1], s[2]));
        Set<Lang> result = EnumSet.noneOf(Lang.class);
        if (max <= 0) return result;
        for (Lang lang : Lang.values()) if (s[lang.ordinal()] == max) result.add(lang);
        return result;
    }

    /** Bodovi po jeziku (indeks = Lang.ordinal()); korisno za podešavanje pravila. */
    public static int[] scores(String line) {
        int[] s = new int[Lang.values().length];
        String trimmed = line.strip();
        if (trimmed.isEmpty()) return s;
        if (DIRECTIVE.matcher(trimmed).find()) {
            s[Lang.C.ordinal()] = 6;
            return s;
        }
        // 1) izbaci sadržaj literala i komentare, zapamti šta je pronađeno
        StringBuilder code = new StringBuilder();
        boolean hashComment = false, slashComment = false, blockComment = false;
        boolean floorDiv = false, multiCharSingleQuote = false;
        int n = trimmed.length();
        for (int i = 0; i < n; ) {
            char ch = trimmed.charAt(i);
            if (ch == '"' || ch == '\'') {
                int j = i + 1;
                while (j < n && trimmed.charAt(j) != ch) {
                    if (trimmed.charAt(j) == '\\') j++;
                    j++;
                }
                String content = trimmed.substring(i + 1, Math.min(j, n));
                if (ch == '\'' && content.length() > 1 && content.charAt(0) != '\\') multiCharSingleQuote = true;
                code.append(ch).append(" ".repeat(content.length()));
                if (j < n) code.append(ch);
                i = j + 1;
            } else if (ch == '#') {
                hashComment = true;
                break;
            } else if (ch == '/' && i + 1 < n && trimmed.charAt(i + 1) == '/') {
                String left = code.toString().strip();
                String right = trimmed.substring(i + 2);
                boolean commentPosition = left.isEmpty() || left.endsWith(";") || left.endsWith("{") || left.endsWith("}");
                if (!commentPosition && left.matches(".*[\\w)\\]]") && right.matches("^\\s*[\\w(\\-].*")) {
                    floorDiv = true;       // a // b
                    code.append("//");
                    i += 2;
                } else {
                    slashComment = true;
                    break;
                }
            } else if (ch == '/' && i + 1 < n && trimmed.charAt(i + 1) == '*') {
                blockComment = true;
                break;
            } else {
                code.append(ch);
                i++;
            }
        }
        String c = code.toString().strip();
        int C = Lang.C.ordinal(), J = Lang.JAVA.ordinal(), P = Lang.PYTHON.ordinal();

        // 2) dokazi iz komentara i literala
        if (hashComment) s[P] += c.isEmpty() ? 4 : 3;
        if (slashComment || blockComment) { s[C] += 2; s[J] += 2; }
        if (trimmed.startsWith("/**")) s[J] += 3;
        if (floorDiv) s[P] += 3;
        if (multiCharSingleQuote) s[P] += 3;
        if (trimmed.contains("'''")) s[P] += 4;
        if (trimmed.contains("\"\"\"")) { s[P] += 2; s[J] += 2; }

        // 3) pravila nad kodom
        for (Rule r : RULES) {
            if (r.pattern().matcher(c).find()) { s[C] += r.c(); s[J] += r.java(); s[P] += r.py(); }
        }
        boolean colonEnd = c.endsWith(":");
        if (c.endsWith(";")) { s[C] += 2; s[J] += 2; }
        if (colonEnd && !CASE_OR_DEFAULT.matcher(c).matches()) s[P] += 3;
        if (!colonEnd && JAVA_CLASS.matcher(c).find()) s[J] += 3;
        if (!colonEnd && C_STYLE_HEADER.matcher(c).find()) { s[C] += 1; s[J] += 1; }
        if (c.startsWith("print") && c.matches("^print\\b.*")) {
            if (c.endsWith(";")) s[C] += 3;
            else if (PRINT_CALL.matcher(c).matches()) s[P] += 2;
        }
        return s;
    }
}

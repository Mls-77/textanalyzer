import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

public class TextAnalyzer {

    static final String DATA_DIR = "data";
    static final Set<String> ABBREVIATIONS = new HashSet<>(Arrays.asList(
            "dr", "mr", "ms", "mrs", "prof", "sr", "jr", "st", "vs",
            "e.g", "i.e", "u.s", "u.k"));
    static final Set<String> NEGATIONS = new HashSet<>(Arrays.asList(
            "not", "never", "no", "hardly", "cannot"));
    static final Pattern TOKEN = Pattern.compile(
            "(?:[A-Za-z]\\.){2,}|\\d+(?:[.,]\\d+)*|[A-Za-z]+(?:['\\-][A-Za-z]+)*");

    static class SentimentResult {
        List<String> positive = new ArrayList<>();
        List<String> negative = new ArrayList<>();
        int score = 0;
    }

    static String readTextFile(String path) throws IOException {
        return new String(Files.readAllBytes(Paths.get(path)), StandardCharsets.UTF_8);
    }

    static Set<String> loadWordList(String path) {
        Set<String> words = new HashSet<>();
        try {
            for (String line : Files.readAllLines(Paths.get(path), StandardCharsets.UTF_8)) {
                String w = line.trim().toLowerCase();
                if (!w.isEmpty() && !w.startsWith("#"))
                    words.add(w);
            }
        } catch (IOException e) {
            System.out.println("Warning: could not read " + path + " (using empty list)");
        }
        return words;
    }

    static List<String> splitSentences(String text) {
        List<String> sentences = new ArrayList<>();
        StringBuilder cur = new StringBuilder();
        int n = text.length();
        for (int i = 0; i < n; i++) {
            char c = text.charAt(i);
            cur.append(c);
            if (c != '.' && c != '!' && c != '?')
                continue;

            if (i + 1 < n && isTerminator(text.charAt(i + 1)))
                continue;
            if (c == '.') {
                if (i > 0 && text.charAt(i - 1) == '.')
                    continue;
                if (isDecimalPoint(text, i))
                    continue;
                if (isAbbreviation(text, i))
                    continue;
            }
            int j = i + 1;
            while (j < n && "\"')]\u201D\u2019".indexOf(text.charAt(j)) >= 0)
                j++;
            if (j < n && !Character.isWhitespace(text.charAt(j)))
                continue;
            cur.append(text, i + 1, j);
            i = j - 1;
            addSentence(sentences, cur);
        }
        addSentence(sentences, cur);
        return sentences;
    }

    private static boolean isTerminator(char c) {
        return c == '.' || c == '!' || c == '?';
    }

    private static boolean isDecimalPoint(String text, int i) {
        return i > 0 && i + 1 < text.length()
                && Character.isDigit(text.charAt(i - 1))
                && Character.isDigit(text.charAt(i + 1));
    }

    private static boolean isAbbreviation(String text, int i) {
        int k = i;
        while (k > 0 && !Character.isWhitespace(text.charAt(k - 1)))
            k--;
        String token = text.substring(k, i).toLowerCase()
                .replaceAll("^[(\"'\\[]+", "");
        return ABBREVIATIONS.contains(token);
    }

    private static void addSentence(List<String> list, StringBuilder cur) {
        String s = cur.toString().trim();
        if (!s.isEmpty())
            list.add(s);
        cur.setLength(0);
    }

    static List<String> tokenize(String text) {
        List<String> tokens = new ArrayList<>();
        Matcher m = TOKEN.matcher(text.replace('\u2019', '\''));
        while (m.find())
            tokens.add(m.group());
        return tokens;
    }

    static boolean isNumeric(String token) {
        return Character.isDigit(token.charAt(0));
    }

    static List<String> alphabeticWords(String text) {
        List<String> words = new ArrayList<>();
        for (String t : tokenize(text))
            if (!isNumeric(t))
                words.add(t);
        return words;
    }

    static List<String> numericTokens(String text) {
        List<String> nums = new ArrayList<>();
        for (String t : tokenize(text))
            if (isNumeric(t))
                nums.add(t);
        return nums;
    }

    private static boolean isVowel(char c) {
        return "aeiouy".indexOf(c) >= 0;
    }

    static int countSyllables(String word) {
        int total = 0;
        for (String part : word.toLowerCase().split("-")) {
            String w = part.replaceAll("[^a-z]", "");
            if (w.isEmpty())
                continue;
            int count = 0;
            boolean inGroup = false;
            for (char c : w.toCharArray()) {
                if (isVowel(c)) {
                    if (!inGroup)
                        count++;
                    inGroup = true;
                } else {
                    inGroup = false;
                }
            }
            int len = w.length();
            if (w.endsWith("e")) {
                boolean consonantLe = w.endsWith("le") && len > 2 && !isVowel(w.charAt(len - 3));
                if (!consonantLe && count > 1)
                    count--;
            } else if (w.endsWith("ed") && len > 3 && count > 1) {
                char before = w.charAt(len - 3);
                if (!isVowel(before) && before != 't' && before != 'd')
                    count--;
            }
            total += Math.max(1, count);
        }
        return Math.max(1, total);
    }

    static int totalSyllables(List<String> words) {
        int sum = 0;
        for (String w : words)
            sum += countSyllables(w);
        return sum;
    }

    static double fleschReadingEase(int words, int sentences, int syllables) {
        return 206.835 - 1.015 * ((double) words / sentences)
                - 84.6 * ((double) syllables / words);
    }

    static double fleschKincaidGrade(int words, int sentences, int syllables) {
        return 0.39 * ((double) words / sentences)
                + 11.8 * ((double) syllables / words) - 15.59;
    }

    static String readabilityLabel(double score) {
        if (score >= 90)
            return "Very Easy";
        if (score >= 80)
            return "Easy";
        if (score >= 70)
            return "Fairly Easy";
        if (score >= 60)
            return "Standard";
        if (score >= 50)
            return "Fairly Difficult";
        if (score >= 30)
            return "Difficult";
        return "Very Confusing";
    }

    static Map<String, Integer> wordFrequency(List<String> words, Set<String> stopWords) {
        Map<String, Integer> freq = new LinkedHashMap<>();
        for (String w : words) {
            String lw = w.toLowerCase();
            if (stopWords.contains(lw))
                continue;
            freq.merge(lw, 1, Integer::sum);
        }
        return freq;
    }

    static List<Map.Entry<String, Integer>> topEntries(Map<String, Integer> freq, int k) {
        List<Map.Entry<String, Integer>> list = new ArrayList<>(freq.entrySet());
        list.sort((a, b) -> b.getValue() - a.getValue());
        return list.subList(0, Math.min(k, list.size()));
    }

    static int uniqueWordCount(List<String> words) {
        Set<String> unique = new HashSet<>();
        for (String w : words)
            unique.add(w.toLowerCase());
        return unique.size();
    }

    static double typeTokenRatio(List<String> words) {
        if (words.isEmpty())
            return 0;
        return 100.0 * uniqueWordCount(words) / words.size();
    }

    static double averageWordLength(List<String> words) {
        if (words.isEmpty())
            return 0;
        int total = 0;
        for (String w : words)
            total += w.length();
        return (double) total / words.size();
    }

    static String longestWord(List<String> words) {
        String best = null;
        for (String w : words)
            if (best == null || w.length() > best.length())
                best = w;
        return best;
    }

    static String shortestWord(List<String> words) {
        String best = null;
        for (String w : words)
            if (best == null || w.length() < best.length())
                best = w;
        return best;
    }

    static Map<String, Integer> extractNGrams(List<String> sentences, int n, Set<String> stopWords) {
        Map<String, Integer> counts = new LinkedHashMap<>();
        for (String sentence : sentences) {
            List<String> w = new ArrayList<>();
            for (String t : alphabeticWords(sentence))
                w.add(t.toLowerCase());
            for (int i = 0; i + n <= w.size(); i++) {
                List<String> gram = w.subList(i, i + n);
                boolean allStop = true;
                for (String g : gram)
                    if (!stopWords.contains(g))
                        allStop = false;
                if (allStop)
                    continue;
                counts.merge(String.join(" ", gram), 1, Integer::sum);
            }
        }
        counts.values().removeIf(v -> v < 2);
        return counts;
    }

    static boolean isNegation(String token) {
        return NEGATIONS.contains(token) || token.endsWith("n't");
    }

    static SentimentResult analyzeSentiment(List<String> sentences, Set<String> pos, Set<String> neg) {
        SentimentResult result = new SentimentResult();
        for (String sentence : sentences) {
            List<String> t = new ArrayList<>();
            for (String w : alphabeticWords(sentence))
                t.add(w.toLowerCase());
            for (int i = 0; i < t.size(); i++) {
                int polarity = pos.contains(t.get(i)) ? 1 : neg.contains(t.get(i)) ? -1 : 0;
                if (polarity == 0)
                    continue;
                int negatedAt = -1;
                for (int back = 1; back <= 2 && i - back >= 0; back++) {
                    if (isNegation(t.get(i - back))) {
                        negatedAt = i - back;
                        break;
                    }
                }
                String phrase = t.get(i);
                if (negatedAt >= 0) {
                    polarity = -polarity;
                    phrase = String.join(" ", t.subList(negatedAt, i + 1));
                }
                String signal = "\"" + phrase + "\" (" + String.format("%+d", polarity)
                        + (negatedAt >= 0 ? ", negated)" : ")");
                if (polarity > 0)
                    result.positive.add(signal);
                else
                    result.negative.add(signal);
                result.score += polarity;
            }
        }
        return result;
    }

    static List<String> kwic(List<String> words, String target, int window) {
        List<String> lines = new ArrayList<>();
        for (int i = 0; i < words.size(); i++) {
            if (!words.get(i).equalsIgnoreCase(target))
                continue;
            int from = Math.max(0, i - window);
            int to = Math.min(words.size(), i + window + 1);
            StringBuilder sb = new StringBuilder();
            for (int j = from; j < to; j++) {
                sb.append(j == i ? "[" + words.get(j) + "]" : words.get(j)).append(' ');
            }
            lines.add(sb.toString().trim());
        }
        return lines;
    }

    private static String row(String label, String value) {
        return String.format("%-27s%s\n", label + ":", value);
    }

    private static String joinEntries(List<Map.Entry<String, Integer>> entries, boolean quote) {
        if (entries.isEmpty())
            return "None";
        List<String> parts = new ArrayList<>();
        for (Map.Entry<String, Integer> e : entries) {
            String key = quote ? "\"" + e.getKey() + "\"" : e.getKey();
            parts.add(key + " (" + e.getValue() + ")");
        }
        return String.join(", ", parts);
    }

    static String buildFullReport(String sourceName, String text,
            Set<String> stop, Set<String> pos, Set<String> neg) {
        List<String> sentences = splitSentences(text);
        List<String> words = alphabeticWords(text);
        List<String> numbers = numericTokens(text);
        int nWords = words.size();
        int nSent = sentences.size();
        int syllables = totalSyllables(words);
        String noBreaks = text.replace("\r", "").replace("\n", "");
        int charsWithSpaces = noBreaks.length();
        int charsNoSpaces = noBreaks.replaceAll("\\s", "").length();

        StringBuilder sb = new StringBuilder();
        sb.append("=== TEXT ANALYSIS REPORT ===\n");
        sb.append("Source File: ").append(sourceName).append("\n\n");

        sb.append("--- 1. STRUCTURAL METRICS ---\n");
        sb.append(row("Characters (with spaces)", String.valueOf(charsWithSpaces)));
        sb.append(row("Characters (no spaces)", String.valueOf(charsNoSpaces)));
        sb.append(row("Alphabetic Words", String.valueOf(nWords)));
        sb.append(row("Numeric Tokens", numbers.size()
                + (numbers.isEmpty() ? "" : " (" + String.join(", ", numbers) + ")")));
        sb.append(row("Sentences", String.valueOf(nSent)));
        sb.append(row("Avg. Sentence Length", nSent == 0 ? "N/A"
                : String.format(Locale.US, "%.2f words", (double) nWords / nSent)));

        sb.append("\n--- 2. READABILITY & VOCABULARY ---\n");
        sb.append(row("Estimated Syllables", String.valueOf(syllables)));
        if (nWords == 0 || nSent == 0) {
            sb.append(row("Flesch Reading Ease", "N/A"));
            sb.append(row("Flesch-Kincaid Grade", "N/A"));
        } else {
            double ease = fleschReadingEase(nWords, nSent, syllables);
            sb.append(row("Flesch Reading Ease", String.format(Locale.US, "%.2f / 100 (%s)",
                    ease, readabilityLabel(ease))));
            sb.append(row("Flesch-Kincaid Grade", String.format(Locale.US, "%.2f",
                    fleschKincaidGrade(nWords, nSent, syllables))));
        }
        sb.append(row("Unique Words", String.valueOf(uniqueWordCount(words))));
        sb.append(row("Vocabulary Richness (TTR)", String.format(Locale.US, "%.2f%%", typeTokenRatio(words))));

        sb.append("\n--- 3. TOP KEYWORDS & PHRASES (EXCLUDING STOP-WORDS) ---\n");
        sb.append(row("Top Words", joinEntries(topEntries(wordFrequency(words, stop), 5), false)));
        sb.append(row("Top 2-Grams", joinEntries(topEntries(extractNGrams(sentences, 2, stop), 5), true)));
        sb.append(row("Top 3-Grams", joinEntries(topEntries(extractNGrams(sentences, 3, stop), 5), true)));

        SentimentResult s = analyzeSentiment(sentences, pos, neg);
        String label = s.score > 0 ? "POSITIVE" : s.score < 0 ? "NEGATIVE" : "NEUTRAL";
        sb.append("\n--- 4. SENTIMENT & TONE ANALYSIS ---\n");
        sb.append(row("Positive Signals", s.positive.isEmpty() ? "None" : String.join(", ", s.positive)));
        sb.append(row("Negative Signals", s.negative.isEmpty() ? "None" : String.join(", ", s.negative)));
        sb.append(row("Net Sentiment Score", String.format("%+d (%s)", s.score, label)));
        return sb.toString();
    }

    static void runTests() throws IOException {
        Set<String> stop = loadWordList(DATA_DIR + "/stopwords.txt");
        Set<String> pos = loadWordList(DATA_DIR + "/positive.txt");
        Set<String> neg = loadWordList(DATA_DIR + "/negative.txt");
        List<Path> inputs = new ArrayList<>();
        try (Stream<Path> files = Files.list(Paths.get("tests/inputs"))) {
            files.filter(p -> p.getFileName().toString().endsWith("_input.txt"))
                    .sorted().forEach(inputs::add);
        }
        int passed = 0;
        for (Path in : inputs) {
            String name = in.getFileName().toString();
            Path exp = Paths.get("tests/outputs", name.replace("_input.txt", "_expected_output.txt"));
            String actual = buildFullReport(name, readTextFile(in.toString()), stop, pos, neg);
            String expected = Files.exists(exp) ? readTextFile(exp.toString()).replace("\r\n", "\n") : null;
            boolean ok = actual.equals(expected);
            if (ok)
                passed++;
            System.out.println((ok ? "PASS  " : "FAIL  ") + name);
        }
        System.out.println(passed + " / " + inputs.size() + " tests passed");
    }

    static void printMenu() {
        System.out.println("\n===== TEXT ANALYZER MENU =====");
        System.out.println("1. Total word count");
        System.out.println("2. Unique word count");
        System.out.println("3. Average word length");
        System.out.println("4. Sentence count");
        System.out.println("5. Most frequent words (stop-words excluded)");
        System.out.println("6. Longest word");
        System.out.println("7. Shortest word");
        System.out.println("8. Custom: full readability, n-gram and sentiment report");
        System.out.println("9. Bonus: keyword-in-context (KWIC) search");
        System.out.println("0. Exit");
        System.out.print("Choose an option: ");
    }

    static void runMenu(Scanner in) {
        System.out.print("Enter the path of the text file: ");
        String path = in.nextLine().trim();
        String text;
        try {
            text = readTextFile(path);
        } catch (IOException e) {
            System.out.println("Error: cannot read file \"" + path + "\"");
            return;
        }
        Set<String> stop = loadWordList(DATA_DIR + "/stopwords.txt");
        Set<String> pos = loadWordList(DATA_DIR + "/positive.txt");
        Set<String> neg = loadWordList(DATA_DIR + "/negative.txt");
        List<String> words = alphabeticWords(text);
        List<String> sentences = splitSentences(text);

        while (true) {
            printMenu();
            if (!in.hasNextLine())
                return;
            String choice = in.nextLine().trim();
            switch (choice) {
                case "1":
                    System.out.println("Total words: " + words.size());
                    break;
                case "2":
                    System.out.println("Unique words: " + uniqueWordCount(words));
                    break;
                case "3":
                    System.out.println(String.format(Locale.US,
                            "Average word length: %.2f letters", averageWordLength(words)));
                    break;
                case "4":
                    System.out.println("Sentences: " + sentences.size());
                    break;
                case "5":
                    System.out.println("Most frequent words: "
                            + joinEntries(topEntries(wordFrequency(words, stop), 5), false));
                    break;
                case "6":
                    System.out.println("Longest word: "
                            + (words.isEmpty() ? "N/A" : longestWord(words)));
                    break;
                case "7":
                    System.out.println("Shortest word: "
                            + (words.isEmpty() ? "N/A" : shortestWord(words)));
                    break;
                case "8":
                    String report = buildFullReport(Paths.get(path).getFileName().toString(), text, stop, pos, neg);
                    System.out.println(report);
                    try {
                        Files.write(Paths.get("analysis_report.txt"), report.getBytes(StandardCharsets.UTF_8));
                        System.out.println("(Report saved to analysis_report.txt)");
                    } catch (IOException e) {
                        System.out.println("Could not save analysis_report.txt");
                    }
                    break;
                case "9":
                    System.out.print("Target word: ");
                    String target = in.nextLine().trim();
                    List<String> lines = kwic(words, target, 4);
                    if (lines.isEmpty())
                        System.out.println("\"" + target + "\" not found.");
                    for (String l : lines)
                        System.out.println("... " + l + " ...");
                    break;
                case "0":
                    System.out.println("Goodbye!");
                    return;
                default:
                    System.out.println("Invalid option, try again.");
            }
        }
    }

    public static void main(String[] args) throws IOException {
        if (args.length == 1 && args[0].equals("--test")) {
            runTests();
        } else if (args.length == 2) {
            Set<String> stop = loadWordList(DATA_DIR + "/stopwords.txt");
            Set<String> pos = loadWordList(DATA_DIR + "/positive.txt");
            Set<String> neg = loadWordList(DATA_DIR + "/negative.txt");
            String report = buildFullReport(Paths.get(args[0]).getFileName().toString(),
                    readTextFile(args[0]), stop, pos, neg);
            Files.write(Paths.get(args[1]), report.getBytes(StandardCharsets.UTF_8));
            System.out.println("Report written to " + args[1]);
        } else {
            runMenu(new Scanner(System.in));
        }
    }
}
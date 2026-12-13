# Text Analyzer (Java)

A command-line linguistic and readability analyzer for articles, essays and customer reviews.
It reads a plain-text file and reports sentence/word statistics, Flesch readability scores,
vocabulary richness, top keywords and repeated phrases (n-grams), and negation-aware sentiment.

**Author:** _Your Name_  
**Course project:** String Processing in Java

## Links

- **Presentation:** https://canva.link/8as29vhu3yh90x8
- **Video demo (20 min):** https://rutube.ru/video/private/92e295a3a96641be9f35c5e7e0c34be4/?p=I_tTm9jN6a8rhtaGVtldLg

## Project structure

```
TextAnalyzer/
├── src/TextAnalyzer.java        # all source code (modular static functions)
├── data/
│   ├── stopwords.txt            # stop-words ignored when ranking keywords
│   ├── positive.txt             # positive sentiment words
│   └── negative.txt             # negative sentiment words
├── tests/
│   ├── inputs/testNN_input.txt              # 12 test inputs
│   └── outputs/testNN_expected_output.txt   # 12 expected reports
└── README.md
```

## How to run

Requires Java 11 or newer. Run all commands from the project root (the folder that contains `data/` and `tests/`).

```bash
javac -d out src/TextAnalyzer.java

java -cp out TextAnalyzer                         # interactive menu
java -cp out TextAnalyzer in.txt report.txt       # full report written to a file
java -cp out TextAnalyzer --test                  # run all 12 test cases
```

(With Java 21 you can also skip the compile step: `java src/TextAnalyzer.java`.)

### Menu

| Option | Description                                                                                                           |
| -----: | --------------------------------------------------------------------------------------------------------------------- |
|      1 | Total word count                                                                                                      |
|      2 | Unique word count                                                                                                     |
|      3 | Average word length                                                                                                   |
|      4 | Sentence count                                                                                                        |
|      5 | Most frequent words (stop-words excluded)                                                                             |
|      6 | Longest word                                                                                                          |
|      7 | Shortest word                                                                                                         |
|      8 | **Custom option:** full report (structure, readability, TTR, n-grams, sentiment); also saved to `analysis_report.txt` |
|      9 | **Bonus:** Keyword-in-Context (KWIC) concordance, 4 words on each side                                                |
|      0 | Exit                                                                                                                  |

## Overview

### Design

All logic lives in small static functions, grouped by task:

| Area         | Functions                                                                                                                               |
| ------------ | --------------------------------------------------------------------------------------------------------------------------------------- |
| File I/O     | `readTextFile`, `loadWordList`                                                                                                          |
| Segmentation | `splitSentences`, `isAbbreviation`, `isDecimalPoint`                                                                                    |
| Tokenization | `tokenize`, `alphabeticWords`, `numericTokens`                                                                                          |
| Readability  | `countSyllables`, `totalSyllables`, `fleschReadingEase`, `fleschKincaidGrade`, `readabilityLabel`                                       |
| Vocabulary   | `wordFrequency`, `topEntries`, `uniqueWordCount`, `typeTokenRatio`, `averageWordLength`, `longestWord`, `shortestWord`, `extractNGrams` |
| Sentiment    | `analyzeSentiment`, `isNegation`                                                                                                        |
| Bonus        | `kwic`                                                                                                                                  |
| Output / UI  | `buildFullReport`, `runMenu`, `printMenu`, `runTests`, `main`                                                                           |

`buildFullReport` returns a `String`, so the same code produces the screen output, the report file and the automated test comparison.

### Challenges

- **Sentence boundaries.** A period is not always the end of a sentence. The splitter only ends a sentence when the terminator is followed by whitespace (or end of text) and it is not part of a decimal (`2.5`), an abbreviation (`Dr.`, `Mr.`, `Ms.`, `e.g.`, `i.e.`, `U.S.`) or an ellipsis (`...`). Runs like `?!` and `!!!` count as one boundary.
- **Syllables.** English spelling is irregular, so the counter is a heuristic (see below).
- **Negation.** "not worried" must be positive, not negative. A look-behind window handles this.
- **Edge cases.** Empty files, one-word files, text without punctuation, and division by zero in the readability formulas.

### Possible improvements

- A dictionary-based syllable counter (CMU Pronouncing Dictionary) for higher accuracy.
- Larger sentiment lexicons and handling of intensifiers ("very good").
- More abbreviations (loaded from a file) and support for other languages.
- Reading several files at once and comparing them.

## Algorithms and data structures

**Smart sentence segmentation.** One left-to-right scan with a `StringBuilder`. At each `.`, `!` or `?` it checks: part of a run of terminators? decimal (digit on both sides)? abbreviation (the token before the dot, lower-cased, is in a `HashSet`)? followed by whitespace? Only then the sentence is closed.

**Tokenization.** A single regular expression finds dotted abbreviations (`U.S.`), numbers (`2.5`, `1,000`) and words (`don't`, `well-known`). Numbers are counted separately and do not count as words.

**Syllable counter.**

1. Count contiguous vowel groups (`a e i o u y`).
2. Subtract a silent trailing `-e`, except `-le` after a consonant (`table`, `simple`).
3. Extension: subtract a silent `-ed` after a consonant other than `t`/`d` (`walked`, `reviewed`, but not `wanted`).
4. Every word has at least 1 syllable. Hyphenated words are counted part by part.

**Readability.**

- Reading Ease = 206.835 − 1.015 × (words / sentences) − 84.6 × (syllables / words)
- Grade Level = 0.39 × (words / sentences) + 11.8 × (syllables / words) − 15.59

**Vocabulary richness.** TTR = unique words / total words × 100 %, using a `HashSet` of lower-cased words.

**Keywords and n-grams.** Word frequencies are stored in a `LinkedHashMap`, so ties are ranked by first appearance after a stable sort. Stop-words (from `stopwords.txt`) are removed from keyword ranking. N-grams (2 and 3 words) are built inside each sentence, never across sentence boundaries; only phrases that repeat at least twice are reported, and phrases made only of stop-words are skipped.

**Negation-aware sentiment.** Words from `positive.txt` count +1 and from `negative.txt` count −1. For every sentiment word, the two previous words of the same sentence are checked; if one is a negation (`not`, `never`, `no`, `hardly`, `cannot`, or a word ending in `n't`), the polarity is flipped and the signal is marked as negated.

**KWIC.** A linear scan over the word list; for each match the 4 words before and after are printed.

## Test cases

12 test cases, each with an input file and an expected-output file. `java TextAnalyzer --test` runs the analyzer on every input and compares the result with the expected output.

|   # | Input             | What it checks                                                     |
| --: | ----------------- | ------------------------------------------------------------------ |
|  01 | Sample article    | Normal text, decimal, negation ("not worried")                     |
|  02 | Empty file        | No division by zero, `N/A` values                                  |
|  03 | One word          | Minimal input, no terminator                                       |
|  04 | Abbreviations     | `Mr.`, `Dr.`, `Ms.`, `U.S.`, `e.g.`, `i.e.` do not split sentences |
|  05 | Decimals          | `2.5`, `3.14159`, `1,000` are numeric tokens, not sentence ends    |
|  06 | Ellipses          | `...` does not split; `?!` ends one sentence                       |
|  07 | Negation          | `not good`, `never ... happy`, `hardly helpful`, `cannot hate`     |
|  08 | No punctuation    | One sentence without a terminator                                  |
|  09 | Repeated phrases  | 2-gram and 3-gram extraction, keyword ranking                      |
|  10 | Mixed punctuation | `!!!`, `?!`, `...`, several short sentences                        |
|  11 | Syllable rules    | silent `-e`, `-le`, hyphenated word                                |
|  12 | Multi-line review | Line breaks, blank line, mixed sentiment, number `899.99`          |

## Screenshots

_Real screenshots of the same runs can be added in `docs/` (`menu.png`, `report.png`, `tests.png`). Console output of the runs:_

**Interactive menu** (`tests/inputs/test01_input.txt`, options 1, 5, 9, 0):

```
Enter the path of the text file:
===== TEXT ANALYZER MENU =====
1. Total word count
2. Unique word count
3. Average word length
4. Sentence count
5. Most frequent words (stop-words excluded)
6. Longest word
7. Shortest word
8. Custom: full readability, n-gram and sentiment report
9. Bonus: keyword-in-context (KWIC) search
0. Exit
Choose an option: Total words: 23

===== TEXT ANALYZER MENU =====
1. Total word count
2. Unique word count
3. Average word length
4. Sentence count
5. Most frequent words (stop-words excluded)
6. Longest word
7. Shortest word
8. Custom: full readability, n-gram and sentiment report
9. Bonus: keyword-in-context (KWIC) search
0. Exit
Choose an option: Most frequent words: plan (2), clear (2), smith (1), reviewed (1), million (1)

===== TEXT ANALYZER MENU =====
1. Total word count
2. Unique word count
3. Average word length
4. Sentence count
5. Most frequent words (stop-words excluded)
6. Longest word
7. Shortest word
8. Custom: full readability, n-gram and sentiment report
9. Bonus: keyword-in-context (KWIC) search
0. Exit
Choose an option: Target word: ... report Was the final [plan] clear Yes the plan ...
... plan clear Yes the [plan] was clear and the ...

===== TEXT ANALYZER MENU =====
1. Total word count
2. Unique word count
3. Average word length
4. Sentence count
5. Most frequent words (stop-words excluded)
6. Longest word
7. Shortest word
8. Custom: full readability, n-gram and sentiment report
9. Bonus: keyword-in-context (KWIC) search
0. Exit
Choose an option: Goodbye!
```

**Full report** (option 8) for the sample article:

```
=== TEXT ANALYSIS REPORT ===
Source File: test01_input.txt

--- 1. STRUCTURAL METRICS ---
Characters (with spaces):  130
Characters (no spaces):    107
Alphabetic Words:          23
Numeric Tokens:            1 (2.5)
Sentences:                 3
Avg. Sentence Length:      7.67 words

--- 2. READABILITY & VOCABULARY ---
Estimated Syllables:       29
Flesch Reading Ease:       92.38 / 100 (Very Easy)
Flesch-Kincaid Grade:      2.28
Unique Words:              16
Vocabulary Richness (TTR): 69.57%

--- 3. TOP KEYWORDS & PHRASES (EXCLUDING STOP-WORDS) ---
Top Words:                 plan (2), clear (2), smith (1), reviewed (1), million (1)
Top 2-Grams:               None
Top 3-Grams:               None

--- 4. SENTIMENT & TONE ANALYSIS ---
Positive Signals:          "clear" (+1), "clear" (+1), "not worried" (+1, negated)
Negative Signals:          None
Net Sentiment Score:       +3 (POSITIVE)
```

**Automated tests** (`java TextAnalyzer --test`):

```
PASS  test01_input.txt
PASS  test02_input.txt
PASS  test03_input.txt
PASS  test04_input.txt
PASS  test05_input.txt
PASS  test06_input.txt
PASS  test07_input.txt
PASS  test08_input.txt
PASS  test09_input.txt
PASS  test10_input.txt
PASS  test11_input.txt
PASS  test12_input.txt
12 / 12 tests passed
```

## Notes on the sample report from the assignment

Our output for the sample article matches the assignment's sample (130 / 107 characters, 23 words, 3 sentences, 29 syllables, Flesch 92.38, grade 2.28, sentiment +3). Some values differ because they are counted strictly from the definitions: unique words are **16** (TTR 69.57 %), since `2.5` is a number and not a word; there is no repeated 2-gram, because "the plan" appears only once as a pair; and the tied keywords after "plan" and "clear" are listed in order of first appearance (`smith`, `reviewed`, `million`).

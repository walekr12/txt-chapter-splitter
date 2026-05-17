package com.example.txtchaptersplitter;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

final class ChapterExtractor {
    private static final Pattern CHAPTER_PATTERN = Pattern.compile(
            "^\\s*第\\s*([0-9０-９]+|[零〇一二两三四五六七八九十百千万]+)\\s*[章节回卷部集篇].*$");

    private ChapterExtractor() {
    }

    static Result countRange(BufferedReader reader, int startChapter, int endChapter) throws IOException {
        Result result = new Result();
        scan(reader, startChapter, endChapter, null, result);
        return result;
    }

    static Result writeRange(
            BufferedReader reader,
            int startChapter,
            int endChapter,
            BufferedWriter writer
    ) throws IOException {
        Result result = new Result();
        scan(reader, startChapter, endChapter, writer, result);
        writer.flush();
        return result;
    }

    private static void scan(
            BufferedReader reader,
            int startChapter,
            int endChapter,
            BufferedWriter writer,
            Result result
    ) throws IOException {
        String line;
        boolean collecting = false;

        while ((line = reader.readLine()) != null) {
            Integer chapter = parseChapterNumber(line);
            if (chapter != null) {
                if (chapter > endChapter && collecting) {
                    break;
                }
                collecting = chapter >= startChapter && chapter <= endChapter;
                if (collecting) {
                    result.firstMatchedChapter = result.firstMatchedChapter == 0 ? chapter : result.firstMatchedChapter;
                    result.lastMatchedChapter = chapter;
                    result.matchedChapterCount++;
                }
            }

            if (collecting) {
                result.lineCount++;
                result.charCount += countVisibleChars(line);
                if (writer != null) {
                    writer.write(line);
                    writer.newLine();
                }
            }
        }
    }

    static Integer parseChapterNumber(String line) {
        Matcher matcher = CHAPTER_PATTERN.matcher(line);
        if (!matcher.matches()) {
            return null;
        }

        String raw = matcher.group(1);
        if (raw.matches("[0-9０-９]+")) {
            return Integer.parseInt(toAsciiDigits(raw));
        }
        return chineseNumberToInt(raw);
    }

    private static String toAsciiDigits(String value) {
        StringBuilder builder = new StringBuilder(value.length());
        for (int i = 0; i < value.length(); i++) {
            char ch = value.charAt(i);
            if (ch >= '０' && ch <= '９') {
                builder.append((char) ('0' + ch - '０'));
            } else {
                builder.append(ch);
            }
        }
        return builder.toString();
    }

    private static int countVisibleChars(String line) {
        int count = 0;
        for (int i = 0; i < line.length(); i++) {
            if (!Character.isWhitespace(line.charAt(i))) {
                count++;
            }
        }
        return count;
    }

    private static int chineseNumberToInt(String value) {
        int result = 0;
        int section = 0;
        int number = 0;

        for (int i = 0; i < value.length(); i++) {
            int digit = chineseDigit(value.charAt(i));
            if (digit >= 0) {
                number = digit;
                continue;
            }

            int unit = chineseUnit(value.charAt(i));
            if (unit == 10000) {
                section = (section + number) * unit;
                result += section;
                section = 0;
                number = 0;
            } else if (unit > 0) {
                section += (number == 0 ? 1 : number) * unit;
                number = 0;
            }
        }

        return result + section + number;
    }

    private static int chineseDigit(char ch) {
        switch (ch) {
            case '零':
            case '〇':
                return 0;
            case '一':
                return 1;
            case '二':
            case '两':
                return 2;
            case '三':
                return 3;
            case '四':
                return 4;
            case '五':
                return 5;
            case '六':
                return 6;
            case '七':
                return 7;
            case '八':
                return 8;
            case '九':
                return 9;
            default:
                return -1;
        }
    }

    private static int chineseUnit(char ch) {
        switch (ch) {
            case '十':
                return 10;
            case '百':
                return 100;
            case '千':
                return 1000;
            case '万':
                return 10000;
            default:
                return -1;
        }
    }

    static final class Result {
        int matchedChapterCount;
        int firstMatchedChapter;
        int lastMatchedChapter;
        long charCount;
        long lineCount;

        boolean hasContent() {
            return matchedChapterCount > 0 && charCount > 0;
        }
    }
}

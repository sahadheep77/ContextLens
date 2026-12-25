package com.contextlens.service;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;

public class SourceReader {

    private SourceReader() {
    }

    public static String readLines(String absoluteFilePath, int startLine, int endLine) throws IOException {
        Path path = Paths.get(absoluteFilePath);
        List<String> allLines = Files.readAllLines(path);
        if (startLine < 1 || endLine < startLine) {
            throw new IllegalStateException(
                    "startLine or endLine is invalid : startLine = " + startLine + ", endLine = " + endLine);
        }
        if (startLine > allLines.size()) {
            throw new IllegalStateException("startLine is greater than the number of lines in the file : " + startLine);
        }
        int fromIndex = startLine - 1;
        int toIndex = Math.min(endLine, allLines.size());

        List<String> extracted = allLines.subList(fromIndex, toIndex);
        return String.join(System.lineSeparator(), extracted);
    }

    public static boolean exists(String absoluteFilePath) {
        return Files.isRegularFile(Paths.get(absoluteFilePath));
    }
}

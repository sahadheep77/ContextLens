package com.contextlens.service;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;

public class SourceReader {

    private SourceReader() {}

    public static String readLines(String absoluteFilePath, int startLine, int endLine) throws IOException {
        Path path = Paths.get(absoluteFilePath);
        List<String> allLines = Files.readAllLines(path);

        // TODO: Validate startLine >= 1, startLine <= endLine, and startLine <= allLines.size() before subList.
        int fromIndex = startLine - 1;
        int toIndex = Math.min(endLine, allLines.size());

        List<String> extracted = allLines.subList(fromIndex, toIndex);
        return String.join(System.lineSeparator(), extracted);
    }

    public static boolean exists(String absoluteFilePath) {
        return Files.isRegularFile(Paths.get(absoluteFilePath));
    }
}

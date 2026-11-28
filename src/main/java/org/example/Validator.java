package org.example;

import java.util.ArrayList;
import java.util.List;

public class Validator {
    private static final String LINE_EMPTY = "Linia nie może być pusta.";
    private static final String TITLE_BLANK = "Tytuł piosenki nie może być pusty.";
    private static final String ARTIST_BLANK = "Artysta nie może być pusty.";
    private static final String INCORRECT_COLUMN_NUMBER = "Nieprawidłowa liczba kolumn.";
    private static final String INCORRECT_DESC_FORMAT = "Nieprawidłowy format opisu utworu.";
    private static final String COMMA_MISSING = "Linia musi zawierać przecinek.";

    public List<String> validateCsvLine(String line) {
        List<String> errorList = new ArrayList<>();
        if (line.isBlank()) {
            errorList.add(LINE_EMPTY);
            return errorList;
        }

        String[] lineComponents = line.split(";", -1);
        if (lineComponents.length != 2) {
            errorList.add(INCORRECT_COLUMN_NUMBER);
        }
        return errorList;
    }

    public List<String> validateM3uLine(String line) {
        List<String> errorList = new ArrayList<>();
        if (line.isBlank()) {
            errorList.add(LINE_EMPTY);
            return errorList;
        }

        if (!line.contains(",")) {
            errorList.add(COMMA_MISSING);
            return errorList;
        }


        String[] lineComponents = line.substring(line.indexOf(",") + 1).split(" - ", 2);
        if (lineComponents.length < 2) {
            errorList.add(INCORRECT_DESC_FORMAT);
        }

        return errorList;
    }

    public List<String> validateSong(Song song) {
        List<String> errorList = new ArrayList<>();

        if (song.artist().isBlank()) {
            errorList.add(ARTIST_BLANK);
        }

        if (song.title().isBlank()) {
            errorList.add(TITLE_BLANK);
        }

        return errorList;
    }
}

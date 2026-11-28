package org.example;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class ValidatorTest {
    private final Validator validator = new Validator();

    @Test
    void shouldReturnNoErrorsForCorrectLine() {
        List<String> errors = validator.validateCsvLine("Test;Test");
        assertTrue(errors.isEmpty());
    }

    @Test
    void shouldReturnErrorForEmptyLine() {
        List<String> errors = validator.validateCsvLine("");
        assertEquals(1, errors.size());
        assertEquals("Linia nie może być pusta.", errors.getFirst());
    }

    @Test
    void shouldReturnErrorForIncorrectColumnNumber() {
        List<String> errors = validator.validateCsvLine("Test;Test;Test");
        assertEquals(1, errors.size());
        assertEquals("Nieprawidłowa liczba kolumn.", errors.getFirst());
    }

    @Test
    void shouldReturnErrorForBlankInput() {
        List<String> errors = validator.validateCsvLine("    ");
        assertEquals(1, errors.size());
        assertEquals("Linia nie może być pusta.", errors.getFirst());
    }

    @Test
    void shouldReturnNoErrorsForCorrectSong() {
        Song song = new Song("Test", "Test");
        List<String> errors = validator.validateSong(song);
        assertTrue(errors.isEmpty());
    }

    @Test
    void shouldReturnErrorForEmptyTitle() {
        Song song = new Song("Test", "");
        List<String> errors = validator.validateSong(song);
        assertEquals(1, errors.size());
        assertEquals("Tytuł piosenki nie może być pusty.", errors.getFirst());
    }

    @Test
    void shouldReturnErrorForEmptyArtist() {
        Song song = new Song("", "Test");
        List<String> errors = validator.validateSong(song);
        assertEquals(1, errors.size());
        assertEquals("Artysta nie może być pusty.", errors.getFirst());
    }

    @Test
    void shouldReturnErrorForBlankFields() {
        Song song = new Song("   ", "   ");
        List<String> errors = validator.validateSong(song);
        assertEquals(2, errors.size());
        assertEquals("Tytuł piosenki nie może być pusty.", errors.get(0));
        assertEquals("Artysta nie może być pusty.", errors.get(1));
    }
}

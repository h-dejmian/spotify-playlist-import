package org.example;

public record Song(String artist, String title) {
    @Override
    public String toString() {
        return "Artysta: " + artist + "\n" +
                "Utwór: " + title + "\n";
    }
}

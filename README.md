
# Spotify Playlist Import

Aplikacja służąca do importowania list utworów do serwisu Spotify na podstawie plików wejściowych w formacie M3U8 lub CSV.

## Jak to działa?

Program odczytuje plik wejściowy, identyfikuje wykonawcę oraz tytuł każdego utworu, a następnie — za pomocą Spotify Web API — próbuje odnaleźć odpowiadające im nagrania i dodać je do nowo utworzonej playlisty użytkownika.

Po zakończeniu importu wyświetlany jest raport zawierający informacje o błędach oraz utworach, których nie udało się odnaleźć.

## Obsługiwane formaty plików

### M3U8

Przykładowy plik:

```text
#EXTM3U
#EXTINF:226,Metallica - Nothing Else Matters
G:\mp3\music\Metallica - Nothing Else Matters.mp3
#EXTINF:223,Queen - Bohemian Rhapsody
G:\test.mp3
```

Program odczytuje wykonawcę i tytuł z wpisów `#EXTINF`. Ścieżki do plików audio nie są wykorzystywane.

### CSV

Przykładowy plik:

```text
Metallica;Nothing Else Matters
Queen;Bohemian Rhapsody
```

Każdy wiersz zawiera wykonawcę i tytuł utworu oddzielone średnikiem.

# Advanced Auto Miner (Fabric 1.21.4, klient)

## Instalacja (gotowy JAR)
1. Zainstaluj Fabric Loader dla 1.21.4 (https://fabricmc.net/use/installer/).
2. Wrzuć `fabric-api` (0.119.2+1.21.4 lub nowszy dla 1.21.4) oraz `advanced-auto-miner-1.0.0.jar` do `.minecraft/mods`.

## Kompilacja
Wymagane: JDK 21, Gradle 8.12+ (albo wygeneruj wrapper: `gradle wrapper --gradle-version 8.12`).
```
gradle build          # lub ./gradlew build
```
JAR: `build/libs/advanced-auto-miner-1.0.0.jar` (nie używaj `-sources.jar`).
Wersje (yarn / loader / fabric-api) sprawdź na https://fabricmc.net/develop/ i popraw w `gradle.properties`.

## Pierwsze uruchomienie
1. RIGHT SHIFT – GUI. `/automod` – to samo.
2. Zakładka Auto Sell: wpisz komendę sklepu, kliknij **Nagraj** przy przedmiocie – bot otworzy /sklep,
   Ty klikasz sloty (kategoria → przedmiot → przycisk sprzedaży) i zamykasz okno ESC. Sloty zapiszą się.
   To samo w Auto Repair, jeśli /repair otwiera GUI.
3. START. Wyłączenie: STOP, `/automod stop`, END (Emergency), albo wciśnięcie WASD/Spacji.

## Komendy
/automod, /automod start|stop|status|sell|reload

## Build bez instalowania czegokolwiek (GitHub Actions)
1. Załóż puste repo na GitHubie i wgraj zawartość tego projektu (razem z `.github`).
2. Zakładka Actions -> workflow "build" -> po zakończeniu pobierz artefakt `advanced-auto-miner` (to JAR).

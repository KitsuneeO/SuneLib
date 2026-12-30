# SuneLib

**Autor / Author:** KitsuneeO · **Licencja / License:** MIT

---

## 🇵🇱 Polski

SuneLib to biblioteka konfiguracji dla modów klienckich Fabric (Minecraft **1.21 – 26.4.1**) z kompletnym menu konfiguracji renderowanym w całości jako **liquid glass** (płynne szkło): tło, panel główny, pasek boczny, karty, wiersze i wszystkie kontrolki są jedną spójną kompozycją szkła, a nie pojedynczymi „szklanymi” przyciskami.

SuneLib jest **modem wymaganym** przy korzystaniu z menu (Mod Menu jest zależnością wymaganą w `fabric.mod.json`).

### Widoczne są tylko konfiguracje modów autora KitsuneeO

SuneLib uruchamia entrypointy `sunelib` tylko dla modów, które w swoim `fabric.mod.json` mają w polu `authors` wpis **`KitsuneeO`**. Konfiguracje modów innych autorów są pomijane (z wpisem w logu). Własna konfiguracja pokazowa SuneLib („SuneLib Showcase”) jest zawsze dostępna i również należy do KitsuneeO.

### Funkcje

- API konfiguracji: strony, toggle, suwaki (`double`/`int` z sufiksem), wybór z listy, pole tekstowe, keybind, kolor RGB.
- Zapis i odczyt JSON: `config/sunelib/<modid>.json` (każdy mod ma własny plik, wartości domyślne i wykrywanie zmian).
- Menu w stylu liquid glass: tło z aurorą, rozmycie sceny, załamanie światła, dyspersja chromatyczna, rim light, cienie i sheen.
- Integracja z Mod Menu: przycisk „Configure” dla SuneLib oraz osobny ekran konfiguracji dla każdego podłączonego modu (przez `getProvidedConfigScreenFactories()`).
- Wsparcie 12 przedziałów wersji Minecrafa od 1.21 do 26.4.1 (zobacz tabelę niżej).

### Instalacja

1. Zainstaluj Fabric Loader oraz **Mod Menu** (wymagane).
2. Wrzuć plik `sunelib-<wersja>-<mc>.jar` pasujący do swojej wersji Minecrafta do folderu `mods`.

### Użycie API (dla modów KitsuneeO)

Dodaj zależność od SuneLib w `fabric.mod.json` swojego moda:

```json
{
  "depends": {
    "sunelib": ">=1.0.0"
  },
  "entrypoints": {
    "sunelib": ["com.example.mojmod.MojModConfig"]
  }
}
```

Zarejestruj konfigurację w entrypoincie `sunelib`:

```java
package com.example.mojmod;

import com.sunelib.api.SuneConfig;
import com.sunelib.api.SuneKeys;
import com.sunelib.api.SunelibEntrypoint;

public final class MojModConfig implements SunelibEntrypoint {
    @Override
    public void registerConfigs() {
        SuneConfig.builder("mojmod", "Mój Mod")
                .description("Ustawienia mojego moda")
                .icon("MM")
                .accentColor(0x6EA8FF)
                .page("general", "Ogólne", "Podstawowe ustawienia", "G", page -> page
                        .toggle("wlaczony", "Włączony", "Czy mod ma działać", true)
                        .choice("tryb", "Tryb", "Wybierz tryb pracy", "Szybki", "Szybki", "Dokładny", "Cichy")
                        .keybind("klawisz", "Klawisz menu", "Klawisz otwierający menu", SuneKeys.KEY_RIGHT_SHIFT)
                        .slider("glosnosc", "Głośność", "Głośność efektów", 0.8, 0.0, 1.0, 0.05)
                        .intSlider("promien", "Promień", "Promień działania w blokach", 8, 1, 32, 1, " bl.")
                        .text("nazwa", "Nazwa", "Nazwa wyświetlana", "Gracz", 24)
                        .color("kolor", "Kolor", "Kolor akcentu", 0x6EA8FF))
                .register();
    }
}
```

Odczyt wartości w dowolnym miejscu moda:

```java
SuneConfig config = SuneLib.get("mojmod");
boolean on = config.option("general", "wlaczony").getBoolean();
int radius = config.option("general", "promien").getInt();
config.option("general", "tryb").onChange(opt -> System.out.println(opt.getString()));
```

- `SuneConfig.builder(id, nazwa)` – buduje konfigurację; `.register()` rejestruje ją i ładuje JSON.
- `SuneLib.get(modId)` – zwraca zarejestrowaną konfigurację.
- `SuneOption` – `getBoolean()`, `getInt()`, `getDouble()`, `getString()`, `getColor()`, `getKeyCode()`, `setValue(...)`, `reset()`.
- `SuneKeys` – przenośne kody klawiszy, przycisków myszy i modyfikatorów (te same wartości na każdej wspieranej wersji Minecrafta).
- Zmiany są zapisywane automatycznie po zamknięciu menu (Esc / powrót), a także można wywołać `config.save()`.

### Tabela wspieranych wersji

| Moduł Gradle        | Minecraft           | Java | Łańcuch rodziców     |
|---------------------|---------------------|------|----------------------|
| `1.21-1.21.1`       | 1.21 – 1.21.1       | 21   | → 1.21.2-1.21.3 → …  |
| `1.21.2-1.21.3`     | 1.21.2 – 1.21.3     | 21   | → 1.21.4 → …         |
| `1.21.4`            | 1.21.4              | 21   | → 1.21.5 → …         |
| `1.21.5`            | 1.21.5              | 21   | → 1.21.6 → …         |
| `1.21.6`            | 1.21.6              | 21   | → 1.21.7-1.21.8 → …  |
| `1.21.7-1.21.8`     | 1.21.7 – 1.21.8     | 21   | → 1.21.9-1.21.10 → … |
| `1.21.9-1.21.10`    | 1.21.9 – 1.21.10    | 21   | → 1.21.11 → …        |
| `1.21.11`           | 1.21.11             | 21   | → 26.1-26.1.2 → …    |
| `26.1-26.1.2`       | 26.1 – 26.1.2       | 25   | → 26.2               |
| `26.2`              | 26.2                | 25   | → root               |
| `26.3`              | 26.3                | 25   | → 26.2 → root        |
| `26.4-26.4.1`       | 26.4 – 26.4.1       | 25   | → 26.3 → 26.2 → root |

Build: `JAVA_HOME=/usr/lib/jvm/java-25-openjdk ./gradlew collectJars` (wyniki w `build/libs`). Wymagany jest JDK 25 (Loom 1.19).

### Podziękowania / attributions

- Inspiracja wyglądem i podejściem do renderowania szkła: **[ReGlass](https://github.com/RedxAx/ReGlass)** autorstwa RedxAx (licencja MIT). SuneLib nie wymaga instalacji ReGlass i nie kopiuje jego kodu – `GlassRenderer` to własna, samodzielna implementacja kompozytora szkła w OpenGL 3.2. Atrybucja wymagana przez licencję MIT projektu ReGlass.
- Kod zaadaptowany z **[WalksyLib](https://github.com/Walksy/WalksyLib)** autorstwa Walksy (licencja MIT). Pełna treść licencji i informacja o wykorzystaniu kodu znajdują się w **[THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md)**.
- Struktura projektu oparta o własny, warstwowy system budowania wielu wersji Minecrafta (kod SuneLib jest w całości oryginalny).

---

## 🇬🇧 English

SuneLib is a configuration library for Fabric client mods (Minecraft **1.21 – 26.4.1**) with a complete configuration menu rendered entirely as **liquid glass**: the backdrop, main shell, sidebar, cards, rows and every control form one coherent glass composition rather than separate glassy buttons.

SuneLib is a **required mod** whenever the menu is used (Mod Menu is declared as a required dependency in `fabric.mod.json`).

### Only configs from mods authored by KitsuneeO are shown

SuneLib runs `sunelib` entrypoints only for mods whose `fabric.mod.json` lists **`KitsuneeO`** in `authors`. Configs from mods by other authors are skipped (and logged). SuneLib's own showcase config is always available and is authored by KitsuneeO as well.

### Features

- Config API: pages, toggle, sliders (`double`/`int` with suffix), choice list, text field, keybind, RGB colour.
- JSON persistence: `config/sunelib/<modid>.json` (one file per mod, defaults and change detection).
- Liquid-glass menu: aurora backdrop, blurred scene, refraction, chromatic dispersion, rim light, shadows and sheen.
- Mod Menu integration: a "Configure" button for SuneLib and a separate config screen for every connected mod (`getProvidedConfigScreenFactories()`).
- 12 Minecraft version buckets from 1.21 to 26.4.1 (see table above).

### Installation

1. Install Fabric Loader and **Mod Menu** (required).
2. Drop `sunelib-<version>-<mc>.jar` matching your Minecraft version into `mods`.

### API usage (for KitsuneeO's mods)

Declare the dependency and entrypoint in your `fabric.mod.json` (same snippet as the Polish section) and implement `SunelibEntrypoint` as shown above. Use `SuneLib.get("mojmod").option("general", "wlaczony").getBoolean()` to read values, and `SuneKeys.*` for portable key defaults.

Build with JDK 25: `JAVA_HOME=/usr/lib/jvm/java-25-openjdk ./gradlew collectJars` (jars land in `build/libs`).

### Attribution

- Liquid-glass look and rendering approach inspired by **[ReGlass](https://github.com/RedxAx/ReGlass)** by RedxAx (MIT). SuneLib does not require ReGlass and does not copy its code — `GlassRenderer` is an original, self-contained OpenGL 3.2 compositor. Attribution is kept as required by ReGlass' MIT license.
- Code adapted from **[WalksyLib](https://github.com/Walksy/WalksyLib)** by Walksy (MIT License). Full license text and attribution are in **[THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md)**.
- Multi-version project layout built on SuneLib's own layered source-set system (all SuneLib code is original).

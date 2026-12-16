# PocketPlan

PocketPlan to aplikacja na Androida do prowadzenia domowego budżetu. Pozwala zapisywać wydatki i przychody, ustalać miesięczny limit wydatków, śledzić cele oszczędnościowe oraz otrzymywać lokalne powiadomienia. Wszystkie dane są przechowywane lokalnie na urządzeniu.

> Wstępna wersja README – do uzupełnienia w miarę rozwoju projektu.

## Funkcje

- **Pulpit** – przegląd bieżącego miesiąca, bilans, lista transakcji (z możliwością rozwinięcia), podgląd szczegółów transakcji.
- **Transakcje** – dodawanie, edycja i usuwanie wydatków oraz przychodów (kwota, kategoria, opis, data); usuwanie z komunikatem (Snackbar) i możliwością cofnięcia.
- **Kategorie** – domyślne kategorie oraz dodawanie, zmiana nazwy i usuwanie własnych kategorii.
- **Miesięczny limit budżetu** – ustawiany osobno dla wybranego miesiąca; nawigacja między miesiącami i powrót do bieżącego.
- **Statystyki** – podsumowanie miesiąca, wydatki według kategorii oraz wykres słupkowy wydatków w kolejnych miesiącach.
- **Cele oszczędnościowe** – dodawanie, edycja i usuwanie celów (nazwa, kwota docelowa, odłożona kwota) oraz wpłaty na cel.
- **Powiadomienia** (opcjonalne, w Ustawieniach):
  - codzienne przypomnienie o zapisaniu wydatków, o konfigurowalnej godzinie,
  - ostrzeżenie o zbliżaniu się do limitu budżetu po przekroczeniu wybranego progu procentowego (raz w miesiącu dla danego progu).
- **Motyw** – jasny i ciemny, wybór zapisywany w ustawieniach.
- **Ustawienia** – m.in. zarządzanie kategoriami, powiadomieniami, motywem oraz usunięcie wszystkich transakcji.
- Jednorazowy import starych danych z `SharedPreferences` (Gson) do bazy Room.

Interfejs aplikacji jest w języku polskim, a nawigacja dolna obejmuje: Pulpit, Statystyki, Cele, Ustawienia.

## Technologie

- Kotlin, Jetpack Compose, Material 3 (+ Material Icons Extended)
- Room (baza SQLite, wersja schematu 4, migracje 1→2, 2→3, 3→4) z generowaniem kodu przez KSP
- WorkManager – cykliczne przypomnienia
- Lifecycle ViewModel + `StateFlow`
- Gson – import danych historycznych
- JUnit – testy jednostkowe
- Android Gradle Plugin 9.5.1, Kotlin 2.2.10, Gradle 9.6.0 (wrapper), Compose BOM 2026.02.01 (wersje z `gradle/libs.versions.toml`)

## Architektura

Pojedynczy moduł `app`, pakiet `com.example.pocketplan`:

```
app/src/main/java/com/example/pocketplan/
├── MainActivity.kt          # ekrany Compose: Pulpit, Statystyki, Cele, Ustawienia, dodawanie/usuwanie transakcji
├── BudgetViewModel.kt       # stan aplikacji (StateFlow) i logika: transakcje, kategorie, limity, cele, ustawienia
├── Transaction.kt, SavingsGoal.kt, TransactionDates.kt, ThemePreferences.kt
├── data/                    # warstwa danych (Room)
│   ├── PocketPlanDatabase.kt        # baza i migracje
│   ├── TransactionDao.kt            # zapytania
│   └── *Entity.kt, TransactionMapper.kt, ...   # encje: transakcje, kategorie, cele, limity budżetu
├── notifications/           # powiadomienia lokalne
│   ├── NotificationScheduler.kt, ExpenseReminderWorker.kt   # WorkManager
│   ├── BudgetAlertChecker.kt, NotificationHelper.kt, NotificationPrefs.kt
└── ui/theme/                # Color.kt, Theme.kt
```

Testy jednostkowe: `app/src/test/...` (`TransactionDatesTest`, `ReminderTimeInputTest`, `NotificationSchedulerTest`).

## Wymagania

- Android Studio w wersji obsługującej AGP 9.5.1
- JDK 11 lub nowszy (projekt kompiluje się z Javą 11; Android Studio zawiera własne JDK)
- Android SDK: `compileSdk` / `targetSdk` 37, `minSdk` 24 (Android 7.0+)
- Emulator lub urządzenie z Androidem 7.0+
- Dostęp do internetu przy pierwszej synchronizacji Gradle

## Uruchomienie w Android Studio

1. Sklonuj lub skopiuj projekt i otwórz folder `PocketPlan` w Android Studio (**File → Open**).
2. Poczekaj na synchronizację Gradle i pobranie zależności (Android Studio samo zaproponuje brakujące elementy SDK).
3. Wybierz emulator lub podłącz urządzenie z włączonym debugowaniem USB.
4. Uruchom konfigurację `app` (**Run ▶**).
5. Przy pierwszym włączeniu powiadomień zaakceptuj uprawnienie `POST_NOTIFICATIONS` (Android 13+).

Z wiersza poleceń (Windows): `gradlew.bat assembleDebug` oraz `gradlew.bat test` dla testów jednostkowych.

## Plany na przyszłość

- [ ] _(do uzupełnienia)_

## Licencja

_Do uzupełnienia._

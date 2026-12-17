import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.NoSuchElementException;
import java.util.Scanner;

/**
 * Główna klasa programu.
 * Obsługuje logowanie i menu bankomatu.
 */
public class Bankomat {
    private static final int MAKS_PROB_PIN = 3; // liczba prób PIN-u
    private static final Path KATALOG_DANYCH = Paths.get("data"); // pliki z danymi
    private static final DateTimeFormatter FORMAT_DATY_CZASU =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    /** Uruchamia program. */
    public static void main(String[] args) {
        Bank bank;
        try {
            bank = new Bank(KATALOG_DANYCH);
        } catch (IllegalStateException e) {
            System.out.println("Błąd krytyczny: " + e.getMessage());
            return;
        }

        try (Scanner scanner = new Scanner(System.in, StandardCharsets.UTF_8)) {
            uruchomBankomat(bank, scanner);
        } catch (NoSuchElementException e) {
            // Na przykład po Ctrl+Z lub po końcu danych.
            System.out.println("\nBrak danych wejściowych - zamykanie programu.");
        } catch (IllegalStateException e) {
            System.out.println("\nBłąd: " + e.getMessage());
        }
    }

    /** Główna pętla: obsługuje kolejnych klientów. */
    private static void uruchomBankomat(Bank bank, Scanner scanner) {
        while (true) {
            wypiszNaglowek();
            String numerKarty = wczytaj(scanner,
                    "Numer karty (16 cyfr) lub 0, aby zakończyć: ")
                    .replace(" ", "")
                    .replace("-", "");

            // 0 kończy program.
            if (numerKarty.equals("0")) {
                System.out.println("Zamykanie bankomatu. Do widzenia!");
                return;
            }

            // Numer karty musi mieć 16 cyfr.
            if (!numerKarty.matches("\\d{16}")) {
                System.out.println("Nieprawidłowy numer karty. Wpisz dokładnie 16 cyfr.");
                System.out.println();
                continue;
            }

            // Szukamy konta przypisanego do karty.
            Konto konto = bank.znajdzKonto(numerKarty);
            if (konto == null) {
                System.out.println("Nie znaleziono konta o podanym numerze karty.");
                System.out.println();
                continue;
            }

            // Zablokowana karta nie pozwala się zalogować.
            if (konto.isZablokowane()) {
                System.out.println("Ta karta jest zablokowana. Skontaktuj się z bankiem.");
                System.out.println();
                continue;
            }

            if (zaloguj(bank, konto, scanner)) {
                bank.odswiezDzienWyplat(konto);
                System.out.println();
                System.out.println("Witaj, " + konto.getPelneImie() + "!");
                System.out.println();
                obsluzKonto(bank, konto, scanner);
            }
            System.out.println();
        }
    }

    /** Logowanie PIN-em. Po 3 błędach karta jest blokowana. */
    private static boolean zaloguj(Bank bank, Konto konto, Scanner scanner) {
        for (int proba = 1; proba <= MAKS_PROB_PIN; proba++) {
            String pin = wczytaj(scanner, "Podaj PIN: ");
            if (konto.sprawdzPin(pin)) {
                return true;
            }

            int pozostaleProby = MAKS_PROB_PIN - proba;
            if (pozostaleProby > 0) {
                System.out.println("Nieprawidłowy PIN. Pozostałe próby: " + pozostaleProby + ".");
            } else {
                // Trzecia błędna próba blokuje kartę.
                bank.zablokujKonto(konto);
                System.out.println("Nieprawidłowy PIN. Karta została zablokowana "
                        + "po 3 nieudanych próbach.");
            }
        }
        return false;
    }

    /** Pokazuje menu i wykonuje wybraną operację. */
    private static void obsluzKonto(Bank bank, Konto konto, Scanner scanner) {
        while (true) {
            wyswietlMenu();
            String wybor = wczytaj(scanner, "Wybierz opcję: ");
            System.out.println();

            switch (wybor) {
                case "1":
                    pokazSaldo(bank, konto);
                    break;
                case "2":
                    obsluzWplate(bank, konto, scanner);
                    break;
                case "3":
                    obsluzWyplate(bank, konto, scanner);
                    break;
                case "4":
                    obsluzZmianePin(bank, konto, scanner);
                    break;
                case "5":
                    pokazHistorie(bank, konto);
                    break;
                case "6":
                    System.out.println("Wylogowano. Dziękujemy i zapraszamy ponownie.");
                    return;
                default:
                    System.out.println("Nieprawidłowy wybór. Wpisz liczbę od 1 do 6.");
            }
            System.out.println();
        }
    }

    /** Pokazuje saldo i pozostały limit wypłat. */
    private static void pokazSaldo(Bank bank, Konto konto) {
        bank.odswiezDzienWyplat(konto);
        System.out.println("Saldo konta: " + formatujKwote(konto.getSaldo()));
        System.out.println("Wypłacono dzisiaj: " + formatujKwote(konto.getWyplaconoDzis()));
        System.out.println("Pozostały dzienny limit wypłat: "
                + formatujKwote(bank.dostepnyLimitWyplat(konto)));
    }

    /** Obsługuje wpłatę gotówki. */
    private static void obsluzWplate(Bank bank, Konto konto, Scanner scanner) {
        System.out.println("Wpłata gotówki.");
        BigDecimal kwota = wczytajKwote(scanner, "Podaj kwotę wpłaty: ");

        bank.wplac(konto, kwota);
        System.out.println("Wpłacono " + formatujKwote(kwota) + ".");
        System.out.println("Nowe saldo: " + formatujKwote(konto.getSaldo()) + ".");
    }

    /** Obsługuje wypłatę gotówki. */
    private static void obsluzWyplate(Bank bank, Konto konto, Scanner scanner) {
        System.out.println("Wypłata gotówki (kwota musi być wielokrotnością 10 zł).");
        BigDecimal kwota = wczytajKwote(scanner, "Podaj kwotę wypłaty: ");

        // Kwota musi być wielokrotnością 10 zł.
        if (kwota.remainder(BigDecimal.TEN).compareTo(BigDecimal.ZERO) != 0) {
            System.out.println("Wypłata jest możliwa tylko w wielokrotnościach 10 zł.");
            return;
        }

        // Nie można wypłacić więcej, niż jest na koncie.
        if (kwota.compareTo(konto.getSaldo()) > 0) {
            System.out.println("Brak wystarczających środków. Saldo: "
                    + formatujKwote(konto.getSaldo()) + ".");
            return;
        }

        // Sprawdzamy dzienny limit wypłat.
        bank.odswiezDzienWyplat(konto);
        BigDecimal dostepnyLimit = bank.dostepnyLimitWyplat(konto);
        if (kwota.compareTo(dostepnyLimit) > 0) {
            System.out.println("Przekroczony dzienny limit wypłat. Pozostały limit: "
                    + formatujKwote(dostepnyLimit) + ".");
            return;
        }

        bank.wyplac(konto, kwota);
        System.out.println("Wypłacono " + formatujKwote(kwota) + ".");
        System.out.println("Nowe saldo: " + formatujKwote(konto.getSaldo()) + ".");
        System.out.println("Pozostały dzienny limit wypłat: "
                + formatujKwote(bank.dostepnyLimitWyplat(konto)) + ".");
    }

    /** Obsługuje zmianę PIN-u. */
    private static void obsluzZmianePin(Bank bank, Konto konto, Scanner scanner) {
        System.out.println("Zmiana PIN-u (nowy PIN musi mieć dokładnie 4 cyfry).");

        // Najpierw sprawdzamy aktualny PIN.
        String obecnyPin = wczytaj(scanner, "Podaj aktualny PIN: ");
        if (!konto.sprawdzPin(obecnyPin)) {
            System.out.println("Aktualny PIN jest nieprawidłowy. PIN nie został zmieniony.");
            return;
        }

        // Nowy PIN musi mieć dokładnie 4 cyfry.
        String nowyPin = wczytaj(scanner, "Podaj nowy PIN: ");
        if (!nowyPin.matches("\\d{4}")) {
            System.out.println("PIN musi składać się z dokładnie 4 cyfr. PIN nie został zmieniony.");
            return;
        }

        // Nowy PIN musi różnić się od starego.
        if (nowyPin.equals(obecnyPin)) {
            System.out.println("Nowy PIN musi różnić się od aktualnego. PIN nie został zmieniony.");
            return;
        }

        // Nowy PIN trzeba wpisać dwa razy.
        String powtorzonyPin = wczytaj(scanner, "Powtórz nowy PIN: ");
        if (!nowyPin.equals(powtorzonyPin)) {
            System.out.println("Podane PIN-y różnią się. PIN nie został zmieniony.");
            return;
        }

        bank.zmienPin(konto, nowyPin);
        System.out.println("PIN został pomyślnie zmieniony.");
    }

    /** Pokazuje historię operacji. */
    private static void pokazHistorie(Bank bank, Konto konto) {
        List<Operacja> historia = bank.historiaKonta(konto);
        if (historia.isEmpty()) {
            System.out.println("Brak zapisanych operacji.");
            return;
        }

        System.out.println("HISTORIA OPERACJI");
        System.out.printf("%-19s | %-11s | %14s | %17s%n",
                "Data i godzina", "Typ", "Kwota", "Saldo po operacji");
        System.out.println("-".repeat(70));

        for (Operacja operacja : historia) {
            System.out.printf("%-19s | %-11s | %14s | %17s%n",
                    operacja.getData().format(FORMAT_DATY_CZASU),
                    operacja.getTyp(),
                    formatujKwote(operacja.getKwota()),
                    formatujKwote(operacja.getSaldoPo()));
        }
    }

    // Metody pomocnicze

    /** Wyświetla nagłówek ekranu. */
    private static void wypiszNaglowek() {
        System.out.println("========================================");
        System.out.println("           BANKOMAT - KONSOLA           ");
        System.out.println("========================================");
    }

    /** Wyświetla menu. */
    private static void wyswietlMenu() {
        System.out.println("========== MENU ==========");
        System.out.println("1. Sprawdź saldo");
        System.out.println("2. Wpłata gotówki");
        System.out.println("3. Wypłata gotówki");
        System.out.println("4. Zmiana PIN-u");
        System.out.println("5. Historia operacji");
        System.out.println("6. Wyloguj");
        System.out.println("==========================");
    }

    /** Wczytuje jedną linię tekstu. */
    private static String wczytaj(Scanner scanner, String komunikat) {
        System.out.print(komunikat);
        if (!scanner.hasNextLine()) {
            throw new NoSuchElementException("Koniec danych wejściowych.");
        }
        return scanner.nextLine().trim();
    }

    /**
     * Wczytuje kwotę większą od zera.
     * Litery, zero i liczby ujemne są odrzucane.
     */
    private static BigDecimal wczytajKwote(Scanner scanner, String komunikat) {
        while (true) {
            String tekst = wczytaj(scanner, komunikat)
                    .replace(" ", "")
                    .replace("\u00A0", ""); // twarda spacja

            // Sprawdzamy, czy tekst jest poprawną liczbą.
            if (!tekst.matches("[+-]?\\d+(?:[.,]\\d{1,2})?")) {
                System.out.println("Nieprawidłowa kwota. Wpisz liczbę dodatnią, "
                        + "np. 100 lub 250,50.");
                continue;
            }

            BigDecimal kwota;
            try {
                kwota = new BigDecimal(tekst.replace(',', '.'));
            } catch (NumberFormatException e) {
                System.out.println("Nieprawidłowa kwota. Spróbuj ponownie.");
                continue;
            }

            // Kwota musi być większa od zera.
            if (kwota.compareTo(BigDecimal.ZERO) <= 0) {
                System.out.println("Kwota musi być większa od zera.");
                continue;
            }

            return kwota;
        }
    }

    /** Pokazuje kwotę po polsku, np. 1 500,50 zł. */
    private static String formatujKwote(BigDecimal kwota) {
        String tekst = String.format(Locale.US, "%,.2f", kwota);
        return tekst.replace(',', ' ').replace('.', ',') + " zł";
    }
}

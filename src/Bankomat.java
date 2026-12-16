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
 * Konsolowy bankomat.
 *
 * Program działa w pętli: pyta o numer karty i PIN, a po zalogowaniu pozwala
 * sprawdzić saldo, wpłacić pieniądze, wypłacić je, zmienić PIN, zobaczyć historię
 * operacji i się wylogować. Dane kont i historia są przechowywane w plikach CSV
 * w katalogu "data".
 */
public class Bankomat {
    private static final int MAKS_PROB_PIN = 3;
    private static final Path KATALOG_DANYCH = Paths.get("data");
    private static final DateTimeFormatter FORMAT_DATY_CZASU =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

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
            // Sytuacja np. po wciśnięciu Ctrl+Z lub po skończeniu danych wejściowych.
            System.out.println("\nBrak danych wejściowych - zamykanie programu.");
        } catch (IllegalStateException e) {
            System.out.println("\nBłąd: " + e.getMessage());
        }
    }

    /** Główna pętla bankomatu - obsługuje kolejnych klientów aż do wpisania 0. */
    private static void uruchomBankomat(Bank bank, Scanner scanner) {
        while (true) {
            wypiszNaglowek();
            String numerKarty = wczytaj(scanner,
                    "Numer karty (16 cyfr) lub 0, aby zakończyć: ")
                    .replace(" ", "")
                    .replace("-", "");

            if (numerKarty.equals("0")) {
                System.out.println("Zamykanie bankomatu. Do widzenia!");
                return;
            }

            if (!numerKarty.matches("\\d{16}")) {
                System.out.println("Nieprawidłowy numer karty. Wpisz dokładnie 16 cyfr.");
                System.out.println();
                continue;
            }

            Konto konto = bank.znajdzKonto(numerKarty);
            if (konto == null) {
                System.out.println("Nie znaleziono konta o podanym numerze karty.");
                System.out.println();
                continue;
            }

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

    /**
     * Logowanie PIN-em. Klient ma 3 próby; po trzeciej błędnej próbie karta
     * zostaje zablokowana i zapisana w pliku.
     */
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
                bank.zablokujKonto(konto);
                System.out.println("Nieprawidłowy PIN. Karta została zablokowana "
                        + "po 3 nieudanych próbach.");
            }
        }
        return false;
    }

    /** Wyświetla menu i wykonuje wybraną operację, aż do wylogowania. */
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

    /** Opcja 1: saldo oraz informacja o wykorzystaniu dziennego limitu wypłat. */
    private static void pokazSaldo(Bank bank, Konto konto) {
        bank.odswiezDzienWyplat(konto);
        System.out.println("Saldo konta: " + formatujKwote(konto.getSaldo()));
        System.out.println("Wypłacono dzisiaj: " + formatujKwote(konto.getWyplaconoDzis()));
        System.out.println("Pozostały dzienny limit wypłat: "
                + formatujKwote(bank.dostepnyLimitWyplat(konto)));
    }

    /** Opcja 2: wpłata gotówki. */
    private static void obsluzWplate(Bank bank, Konto konto, Scanner scanner) {
        System.out.println("Wpłata gotówki.");
        BigDecimal kwota = wczytajKwote(scanner, "Podaj kwotę wpłaty: ");

        bank.wplac(konto, kwota);
        System.out.println("Wpłacono " + formatujKwote(kwota) + ".");
        System.out.println("Nowe saldo: " + formatujKwote(konto.getSaldo()) + ".");
    }

    /** Opcja 3: wypłata gotówki z kontrolą kwoty, salda i dziennego limitu. */
    private static void obsluzWyplate(Bank bank, Konto konto, Scanner scanner) {
        System.out.println("Wypłata gotówki (kwota musi być wielokrotnością 10 zł).");
        BigDecimal kwota = wczytajKwote(scanner, "Podaj kwotę wypłaty: ");

        if (kwota.remainder(BigDecimal.TEN).compareTo(BigDecimal.ZERO) != 0) {
            System.out.println("Wypłata jest możliwa tylko w wielokrotnościach 10 zł.");
            return;
        }

        if (kwota.compareTo(konto.getSaldo()) > 0) {
            System.out.println("Brak wystarczających środków. Saldo: "
                    + formatujKwote(konto.getSaldo()) + ".");
            return;
        }

        // Przed sprawdzeniem limitu upewniamy się, że liczymy wypłaty z właściwego dnia.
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

    /** Opcja 4: zmiana PIN-u po potwierdzeniu aktualnego PIN-u. */
    private static void obsluzZmianePin(Bank bank, Konto konto, Scanner scanner) {
        System.out.println("Zmiana PIN-u (nowy PIN musi mieć dokładnie 4 cyfry).");

        String obecnyPin = wczytaj(scanner, "Podaj aktualny PIN: ");
        if (!konto.sprawdzPin(obecnyPin)) {
            System.out.println("Aktualny PIN jest nieprawidłowy. PIN nie został zmieniony.");
            return;
        }

        String nowyPin = wczytaj(scanner, "Podaj nowy PIN: ");
        if (!nowyPin.matches("\\d{4}")) {
            System.out.println("PIN musi składać się z dokładnie 4 cyfr. PIN nie został zmieniony.");
            return;
        }

        if (nowyPin.equals(obecnyPin)) {
            System.out.println("Nowy PIN musi różnić się od aktualnego. PIN nie został zmieniony.");
            return;
        }

        String powtorzonyPin = wczytaj(scanner, "Powtórz nowy PIN: ");
        if (!nowyPin.equals(powtorzonyPin)) {
            System.out.println("Podane PIN-y różnią się. PIN nie został zmieniony.");
            return;
        }

        bank.zmienPin(konto, nowyPin);
        System.out.println("PIN został pomyślnie zmieniony.");
    }

    /** Opcja 5: historia operacji zalogowanego klienta. */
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

    // ---------------------------------------------------------------------
    // Pomocnicze metody konsoli
    // ---------------------------------------------------------------------

    private static void wypiszNaglowek() {
        System.out.println("========================================");
        System.out.println("           BANKOMAT - KONSOLA           ");
        System.out.println("========================================");
    }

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

    /**
     * Wczytuje całą linię od użytkownika. Jeśli dane wejściowe się skończyły,
     * rzuca NoSuchElementException, które main obsługuje i kończy program.
     */
    private static String wczytaj(Scanner scanner, String komunikat) {
        System.out.print(komunikat);
        if (!scanner.hasNextLine()) {
            throw new NoSuchElementException("Koniec danych wejściowych.");
        }
        return scanner.nextLine().trim();
    }

    /**
     * Wczytuje poprawną kwotę większą od zera. Dopuszcza przecinek lub kropkę
     * jako separator dziesiętny i maksymalnie dwa miejsca po separatorze.
     * Błędne dane (litery, zero, liczby ujemne) powodują ponowne pytanie,
     * a nie zakończenie programu.
     */
    private static BigDecimal wczytajKwote(Scanner scanner, String komunikat) {
        while (true) {
            String tekst = wczytaj(scanner, komunikat)
                    .replace(" ", "")
                    .replace("\u00A0", ""); // twarda spacja, np. po wklejeniu kwoty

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

            if (kwota.compareTo(BigDecimal.ZERO) <= 0) {
                System.out.println("Kwota musi być większa od zera.");
                continue;
            }

            return kwota;
        }
    }

    /** Formatuje kwotę po polsku, np. 1500.5 -> "1 500,50 zł". */
    private static String formatujKwote(BigDecimal kwota) {
        String tekst = String.format(Locale.US, "%,.2f", kwota);
        return tekst.replace(',', ' ').replace('.', ',') + " zł";
    }
}

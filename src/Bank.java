import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/**
 * Klasa banku.
 * Przechowuje konta i historię oraz zapisuje dane do plików CSV.
 */
public class Bank {
    /** Największa kwota, jaką można wypłacić dziennie z jednego konta. */
    public static final BigDecimal DZIENNY_LIMIT_WYPLAT = new BigDecimal("1000.00");

    private static final String SEPARATOR = ";";
    private static final String NAGLOWEK_KONT =
            "numer_karty;pin;imie;nazwisko;saldo;zablokowane;wyplacono_dzis;dzien_wyplat";
    private static final String NAGLOWEK_HISTORII =
            "numer_karty;data;typ;kwota;saldo_po";
    private static final DateTimeFormatter FORMAT_DATY = DateTimeFormatter.ofPattern("yyyy-MM-dd");
    private static final DateTimeFormatter FORMAT_DATY_CZASU =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final Path plikKont; // plik z kontami
    private final Path plikHistorii; // plik z historią
    private final List<Konto> konta = new ArrayList<>(); // lista kont
    private final List<Operacja> operacje = new ArrayList<>(); // lista operacji

    /** Wczytuje dane z podanego katalogu. */
    public Bank(Path katalogDanych) {
        this.plikKont = katalogDanych.resolve("konta.csv");
        this.plikHistorii = katalogDanych.resolve("historia.csv");
        utworzKatalog(katalogDanych);
        wczytajKonta();
        wczytajHistorie();
    }

    // ---------------------------------------------------------------------
    // Wczytywanie i zapisywanie danych
    // ---------------------------------------------------------------------

    /** Tworzy katalog, jeśli jeszcze nie istnieje. */
    private void utworzKatalog(Path katalog) {
        try {
            Files.createDirectories(katalog);
        } catch (IOException e) {
            throw new IllegalStateException("Nie można utworzyć katalogu danych: " + katalog, e);
        }
    }

    /** Wczytuje konta z pliku CSV. */
    private void wczytajKonta() {
        try {
            // Jeśli nie ma pliku kont, tworzymy przykładowe konta.
            if (!Files.exists(plikKont) || Files.size(plikKont) == 0) {
                dodajPrzykladoweKonta();
                zapiszKonta();
                return;
            }

            List<String> linie = Files.readAllLines(plikKont, StandardCharsets.UTF_8);
            // Pierwszy wiersz to nagłówek, więc zaczynamy od drugiego.
            for (int i = 1; i < linie.size(); i++) {
                String linia = linie.get(i).trim();
                if (linia.isEmpty()) {
                    continue;
                }
                try {
                    konta.add(parsujKonto(linia));
                } catch (RuntimeException e) {
                    // Błędny wiersz pomijamy, aby program dalej działał.
                    System.out.println("Uwaga: pominięto nieprawidłowy wiersz " + (i + 1)
                            + " w pliku kont.");
                }
            }
        } catch (IOException e) {
            throw new IllegalStateException("Nie można odczytać pliku kont: " + plikKont, e);
        }
    }

    /** Czyta jedno konto z wiersza CSV. */
    private Konto parsujKonto(String linia) {
        String[] dane = linia.split(SEPARATOR, -1);
        if (dane.length != 8) {
            throw new IllegalArgumentException("Nieprawidłowa liczba kolumn.");
        }

        String numerKarty = dane[0].trim();
        String pin = dane[1].trim();
        String imie = dane[2].trim();
        String nazwisko = dane[3].trim();
        BigDecimal saldo = new BigDecimal(dane[4].trim());

        String zablokowaneTekst = dane[5].trim().toLowerCase();
        boolean zablokowane;
        if (zablokowaneTekst.equals("true")) {
            zablokowane = true;
        } else if (zablokowaneTekst.equals("false")) {
            zablokowane = false;
        } else {
            throw new IllegalArgumentException("Nieprawidłowa wartość pola zablokowane.");
        }

        BigDecimal wyplaconoDzis = new BigDecimal(dane[6].trim());
        String dzienTekst = dane[7].trim();
        LocalDate dzienWyplat = dzienTekst.isEmpty()
                ? null
                : LocalDate.parse(dzienTekst, FORMAT_DATY);

        return new Konto(numerKarty, pin, imie, nazwisko, saldo,
                zablokowane, wyplaconoDzis, dzienWyplat);
    }

    /** Zapisuje wszystkie konta do pliku CSV. */
    private void zapiszKonta() {
        List<String> linie = new ArrayList<>();
        linie.add(NAGLOWEK_KONT);

        for (Konto konto : konta) {
            String dzien = konto.getDzienWyplat() == null
                    ? ""
                    : konto.getDzienWyplat().format(FORMAT_DATY);

            linie.add(String.join(SEPARATOR,
                    konto.getNumerKarty(),
                    konto.getPin(),
                    konto.getImie(),
                    konto.getNazwisko(),
                    formatujDoCsv(konto.getSaldo()),
                    String.valueOf(konto.isZablokowane()),
                    formatujDoCsv(konto.getWyplaconoDzis()),
                    dzien));
        }

        zapiszLinie(plikKont, linie, "kont");
    }

    /** Wczytuje historię operacji z pliku CSV. */
    private void wczytajHistorie() {
        try {
            if (!Files.exists(plikHistorii) || Files.size(plikHistorii) == 0) {
                zapiszHistorie();
                return;
            }

            List<String> linie = Files.readAllLines(plikHistorii, StandardCharsets.UTF_8);
            for (int i = 1; i < linie.size(); i++) {
                String linia = linie.get(i).trim();
                if (linia.isEmpty()) {
                    continue;
                }
                try {
                    operacje.add(parsujOperacje(linia));
                } catch (RuntimeException e) {
                    System.out.println("Uwaga: pominięto nieprawidłowy wiersz " + (i + 1)
                            + " w pliku historii.");
                }
            }
        } catch (IOException e) {
            throw new IllegalStateException("Nie można odczytać pliku historii: " + plikHistorii, e);
        }
    }

    /** Czyta jedną operację z wiersza CSV. */
    private Operacja parsujOperacje(String linia) {
        String[] dane = linia.split(SEPARATOR, -1);
        if (dane.length != 5) {
            throw new IllegalArgumentException("Nieprawidłowa liczba kolumn.");
        }

        return new Operacja(
                dane[0].trim(),
                LocalDateTime.parse(dane[1].trim(), FORMAT_DATY_CZASU),
                dane[2].trim(),
                new BigDecimal(dane[3].trim()),
                new BigDecimal(dane[4].trim()));
    }

    /** Zapisuje całą historię do pliku CSV. */
    private void zapiszHistorie() {
        List<String> linie = new ArrayList<>();
        linie.add(NAGLOWEK_HISTORII);

        for (Operacja operacja : operacje) {
            linie.add(String.join(SEPARATOR,
                    operacja.getNumerKarty(),
                    operacja.getData().format(FORMAT_DATY_CZASU),
                    operacja.getTyp(),
                    formatujDoCsv(operacja.getKwota()),
                    formatujDoCsv(operacja.getSaldoPo())));
        }

        zapiszLinie(plikHistorii, linie, "historii");
    }

    /** Zapisuje podane linie do pliku. */
    private void zapiszLinie(Path plik, List<String> linie, String nazwa) {
        try {
            Files.write(plik, linie, StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new IllegalStateException("Nie można zapisać pliku " + nazwa + ": " + plik, e);
        }
    }

    /** Zamienia kwotę na tekst do pliku CSV, np. 150.00. */
    private String formatujDoCsv(BigDecimal kwota) {
        return kwota.setScale(2, RoundingMode.HALF_UP).toPlainString();
    }

    /** Dodaje trzy przykładowe konta. */
    private void dodajPrzykladoweKonta() {
        BigDecimal zero = new BigDecimal("0.00");
        konta.add(new Konto("1111222233334444", "1234", "Jan", "Kowalski",
                new BigDecimal("1500.00"), false, zero, null));
        konta.add(new Konto("5555666677778888", "4321", "Anna", "Nowak",
                new BigDecimal("320.00"), false, zero, null));
        konta.add(new Konto("9999000011112222", "1111", "Piotr", "Zieliński",
                new BigDecimal("5000.00"), false, zero, null));
    }

    // ---------------------------------------------------------------------
    // Operacje bankowe
    // ---------------------------------------------------------------------

    /** Szuka konta po numerze karty. */
    public Konto znajdzKonto(String numerKarty) {
        for (Konto konto : konta) {
            if (konto.getNumerKarty().equals(numerKarty)) {
                return konto;
            }
        }
        return null;
    }

    /** Zeruje sumę wypłat, jeśli zaczął się nowy dzień. */
    public void odswiezDzienWyplat(Konto konto) {
        LocalDate dzisiaj = LocalDate.now();
        if (konto.getDzienWyplat() == null || !konto.getDzienWyplat().equals(dzisiaj)) {
            konto.ustawDzienWyplat(dzisiaj);
            zapiszKonta();
        }
    }

    /** Ile pieniędzy można jeszcze wypłacić dzisiaj. */
    public BigDecimal dostepnyLimitWyplat(Konto konto) {
        BigDecimal pozostalo = DZIENNY_LIMIT_WYPLAT.subtract(konto.getWyplaconoDzis());
        return pozostalo.max(new BigDecimal("0.00"));
    }

    /** Blokuje kartę i zapisuje zmianę. */
    public void zablokujKonto(Konto konto) {
        konto.zablokuj();
        zapiszKonta();
    }

    /** Wpłaca pieniądze i zapisuje operację. */
    public void wplac(Konto konto, BigDecimal kwota) {
        konto.wplac(kwota);
        dodajOperacje(konto, "WPŁATA", kwota);
    }

    /** Wypłaca pieniądze i zapisuje operację. */
    public void wyplac(Konto konto, BigDecimal kwota) {
        konto.wyplac(kwota);
        dodajOperacje(konto, "WYPŁATA", kwota);
    }

    /** Zmienia PIN i zapisuje operację. */
    public void zmienPin(Konto konto, String nowyPin) {
        konto.zmienPin(nowyPin);
        dodajOperacje(konto, "ZMIANA PIN", new BigDecimal("0.00"));
    }

    /** Dodaje operację do historii i zapisuje pliki. */
    private void dodajOperacje(Konto konto, String typ, BigDecimal kwota) {
        operacje.add(new Operacja(konto.getNumerKarty(), LocalDateTime.now(), typ,
                kwota, konto.getSaldo()));
        zapiszKonta();
        zapiszHistorie();
    }

    /** Zwraca historię wybranego konta. */
    public List<Operacja> historiaKonta(Konto konto) {
        List<Operacja> wynik = new ArrayList<>();
        for (Operacja operacja : operacje) {
            if (operacja.getNumerKarty().equals(konto.getNumerKarty())) {
                wynik.add(operacja);
            }
        }
        return wynik;
    }
}

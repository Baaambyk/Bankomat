import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Klasa przechowuje dane jednego konta.
 * Zapisuje też, ile pieniędzy wypłacono dzisiaj.
 */
public class Konto {
    private final String numerKarty; // numer karty klienta
    private String pin; // PIN do logowania
    private final String imie; // imię klienta
    private final String nazwisko; // nazwisko klienta
    private BigDecimal saldo; // pieniądze na koncie
    private boolean zablokowane; // czy karta jest zablokowana
    private BigDecimal wyplaconoDzis; // suma wypłat z dzisiaj
    private LocalDate dzienWyplat; // data ostatniej wypłaty

    /** Tworzy konto z podanymi danymi. */
    public Konto(String numerKarty, String pin, String imie, String nazwisko,
                 BigDecimal saldo, boolean zablokowane,
                 BigDecimal wyplaconoDzis, LocalDate dzienWyplat) {
        this.numerKarty = numerKarty;
        this.pin = pin;
        this.imie = imie;
        this.nazwisko = nazwisko;
        this.saldo = saldo;
        this.zablokowane = zablokowane;
        this.wyplaconoDzis = wyplaconoDzis;
        this.dzienWyplat = dzienWyplat;
    }

    public String getNumerKarty() {
        return numerKarty;
    }

    public String getPin() {
        return pin;
    }

    public String getImie() {
        return imie;
    }

    public String getNazwisko() {
        return nazwisko;
    }

    public String getPelneImie() {
        return imie + " " + nazwisko;
    }

    public BigDecimal getSaldo() {
        return saldo;
    }

    public boolean isZablokowane() {
        return zablokowane;
    }

    public BigDecimal getWyplaconoDzis() {
        return wyplaconoDzis;
    }

    public LocalDate getDzienWyplat() {
        return dzienWyplat;
    }

    /** Sprawdza, czy podany PIN jest poprawny. */
    public boolean sprawdzPin(String podanyPin) {
        return pin.equals(podanyPin);
    }

    /** Ustawia nowy PIN. */
    public void zmienPin(String nowyPin) {
        this.pin = nowyPin;
    }

    /** Blokuje kartę. */
    public void zablokuj() {
        this.zablokowane = true;
    }

    /** Dodaje pieniądze do salda. */
    public void wplac(BigDecimal kwota) {
        saldo = saldo.add(kwota);
    }

    /** Odejmuje pieniądze z salda i zapisuje wypłatę. */
    public void wyplac(BigDecimal kwota) {
        saldo = saldo.subtract(kwota);
        wyplaconoDzis = wyplaconoDzis.add(kwota);
    }

    /** Zaczyna nowy dzień i zeruje sumę wypłat. */
    public void ustawDzienWyplat(LocalDate dzien) {
        this.dzienWyplat = dzien;
        this.wyplaconoDzis = new BigDecimal("0.00");
    }
}

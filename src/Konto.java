import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Model konta klienta bankomatu.
 * Przechowuje dane konta oraz informacje o wypłatach zrobionych danego dnia
 * (potrzebne do pilnowania dziennego limitu).
 */
public class Konto {
    private final String numerKarty;
    private String pin;
    private final String imie;
    private final String nazwisko;
    private BigDecimal saldo;
    private boolean zablokowane;
    private BigDecimal wyplaconoDzis;
    private LocalDate dzienWyplat;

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

    public void zmienPin(String nowyPin) {
        this.pin = nowyPin;
    }

    public void zablokuj() {
        this.zablokowane = true;
    }

    /** Zwiększa saldo po wpłacie. */
    public void wplac(BigDecimal kwota) {
        saldo = saldo.add(kwota);
    }

    /** Zmniejsza saldo i zapisuje kwotę w sumie wypłat z dzisiaj. */
    public void wyplac(BigDecimal kwota) {
        saldo = saldo.subtract(kwota);
        wyplaconoDzis = wyplaconoDzis.add(kwota);
    }

    /** Rozpoczyna nowy dzień wypłat (zeruje sumę wypłaconych pieniędzy). */
    public void ustawDzienWyplat(LocalDate dzien) {
        this.dzienWyplat = dzien;
        this.wyplaconoDzis = new BigDecimal("0.00");
    }
}

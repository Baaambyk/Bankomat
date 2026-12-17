import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Klasa opisuje jedną operację w historii.
 */
public class Operacja {
    private final String numerKarty; // kto wykonał operację
    private final LocalDateTime data; // data i godzina
    private final String typ; // rodzaj operacji
    private final BigDecimal kwota; // kwota operacji
    private final BigDecimal saldoPo; // saldo po operacji

    /** Tworzy nową operację. */
    public Operacja(String numerKarty, LocalDateTime data, String typ,
                    BigDecimal kwota, BigDecimal saldoPo) {
        this.numerKarty = numerKarty;
        this.data = data;
        this.typ = typ;
        this.kwota = kwota;
        this.saldoPo = saldoPo;
    }

    public String getNumerKarty() {
        return numerKarty;
    }

    public LocalDateTime getData() {
        return data;
    }

    public String getTyp() {
        return typ;
    }

    public BigDecimal getKwota() {
        return kwota;
    }

    public BigDecimal getSaldoPo() {
        return saldoPo;
    }
}

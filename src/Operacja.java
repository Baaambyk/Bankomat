import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Pojedynczy wpis w historii operacji: data, typ, kwota i saldo po operacji.
 */
public class Operacja {
    private final String numerKarty;
    private final LocalDateTime data;
    private final String typ;
    private final BigDecimal kwota;
    private final BigDecimal saldoPo;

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

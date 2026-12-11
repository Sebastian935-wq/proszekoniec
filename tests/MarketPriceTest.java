import pl.novarynek.MarketPrice;
import java.util.List;

public class MarketPriceTest {
    private static final long MAX = 999_999_999_999L;
    private static int checks;
    static void expect(String raw, long value) {
        long got = MarketPrice.parseAmount(raw, MAX).orElse(0);
        if (got != value) throw new AssertionError(raw + ": expected " + value + ", got " + got);
        checks++;
    }
    static void offer(List<String> lines, String seller, long price, boolean isOffer) {
        var got = MarketPrice.parse(lines, MAX);
        if (!got.seller().equals(seller) || got.price() != price || got.offer() != isOffer) throw new AssertionError(lines + " => " + got);
        checks++;
    }
    public static void main(String[] args) {
        expect("$130k ($130,000)", 130000);
        expect("$21MLN ($21,000,000)", 21000000);
        expect("$34k", 34000);
        expect("$1.5k", 1500);
        expect("$1,25MLN", 1250000);
        expect("$2k ($2,010)", 2010);
        expect("$ 1\u202f234\u00a0567", 1234567);
        expect("130000$", 130000);
        expect("1.234.567$", 1234567);
        expect("100.00$", 100);
        expect("100,00$", 100);
        expect("$3mld", 3000000000L);
        expect("$0", 0);
        expect("$1.25", 0);
        expect("$1k (brak danych)", 0);
        expect("$1000000000000", 0);
        expect("$-10", 0);
        expect("$130k invalid", 0);
        offer(List.of("» Wystawił: EssaPuchol", "» Koszt $130k ($130,000)", "» Wygaśnie za 28m 14s", "» Kliknij LEWYM, aby zakupić przedmiot!"), "EssaPuchol", 130000, true);
        offer(List.of("§7» §fSprzedawca: Test", "§7Cena: §a130000$"), "Test", 130000, true);
        offer(List.of("» Wystawił: Test", "» Koszt: ??", "Wygaśnie za 2h"), "Test", 0, true);
        offer(List.of("Cena: 12500$", "Wygasa za 1h"), "Nieznany", 12500, true);
        offer(List.of("Filtruj według NARZĘDZI", "Kliknij, aby wybrać ten filtr!"), "Nieznany", 0, false);
        System.out.println("MarketPrice: " + checks + " testów OK");
    }
}

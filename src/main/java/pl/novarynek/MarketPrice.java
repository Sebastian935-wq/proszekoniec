package pl.novarynek;

import java.math.BigDecimal;
import java.util.List;
import java.util.Locale;
import java.util.OptionalLong;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Parser niezależny od Minecrafta. Zwraca wyłącznie pewne, całkowite kwoty. */
public final class MarketPrice {
    private static final Pattern SELLER = Pattern.compile("(?iu)^[\\s»›>➤•-]*(?:wystawi[łl]|sprzedawca)(?:\\s*:\\s*|\\s+)(.+)$");
    private static final Pattern PRICE = Pattern.compile("(?iu)^[\\s»›>➤•-]*(?:koszt|cena)(?:\\s*:\\s*|\\s+)(.+)$");
    private static final Pattern EXACT = Pattern.compile("\\(([^()]*)\\)");
    private static final Pattern AMOUNT = Pattern.compile("(?iu)^\\s*\\$?\\s*([0-9][0-9., ]*)\\s*(k|tys\\.?|mln\\.?|m|mld\\.?|b)?\\s*\\$?\\s*$");
    private MarketPrice() {}

    public record Parsed(String seller, long price, boolean offer) {}

    public static String plain(String line) {
        return line.replaceAll("§.", "").replace('\u00a0', ' ').replace('\u202f', ' ').strip();
    }

    public static boolean expiry(String line) {
        String s = plain(line).toLowerCase(Locale.ROOT);
        return s.contains("wygaśnie za") || s.contains("wygasa za") || s.contains("wygasnie za");
    }

    public static Parsed parse(List<String> lines, long max) {
        String seller = "";
        long price = 0;
        boolean hasPrice = false, hasExpiry = false, purchaseHint = false;
        for (String raw : lines) {
            String line = plain(raw);
            Matcher s = SELLER.matcher(line);
            if (s.matches()) seller = s.group(1).strip();
            Matcher p = PRICE.matcher(line);
            if (p.matches()) {
                hasPrice = true;
                OptionalLong value = parseAmount(p.group(1), max);
                if (value.isPresent()) price = value.getAsLong();
            }
            hasExpiry |= expiry(line);
            String lower = line.toLowerCase(Locale.ROOT);
            purchaseHint |= lower.contains("kliknij") && lower.contains("zakup");
        }
        boolean offer = (!seller.isBlank() && (hasPrice || hasExpiry || purchaseHint)) || (hasPrice && (hasExpiry || purchaseHint));
        return new Parsed(seller.isBlank() ? "Nieznany" : seller, price, offer);
    }

    public static OptionalLong parseAmount(String input, long max) {
        String text = plain(input);
        Matcher exact = EXACT.matcher(text);
        // Jeżeli serwer pokazuje kwotę dokładną w nawiasie, ma ona pierwszeństwo przed zaokrąglonym skrótem.
        if (exact.find()) return number(exact.group(1), max, false);
        return number(text, max, true);
    }

    private static OptionalLong number(String text, long max, boolean allowSuffix) {
        Matcher m = AMOUNT.matcher(plain(text));
        if (!m.matches()) return OptionalLong.empty();
        String suffix = m.group(2);
        if (suffix != null && !allowSuffix) return OptionalLong.empty();
        String digits = m.group(1).strip();
        if (digits.contains(" ")) {
            if (!digits.matches("[0-9]{1,3}( [0-9]{3})+([.,][0-9]+)?")) return OptionalLong.empty();
            digits = digits.replace(" ", "");
        }
        try {
            long multiplier = 1;
            if (suffix != null) {
                multiplier = switch (suffix.toLowerCase(Locale.ROOT).replace(".", "")) {
                    case "k", "tys" -> 1_000L;
                    case "m", "mln" -> 1_000_000L;
                    case "b", "mld" -> 1_000_000_000L;
                    default -> throw new IllegalArgumentException();
                };
                // A single separator before a suffix is interpreted as decimal: 1.5k / 1,5k.
                if (!digits.matches("[0-9]+(?:[.,][0-9]+)?")) return OptionalLong.empty();
                digits = digits.replace(',', '.');
            } else if (digits.matches("[0-9]{1,3}(,[0-9]{3})+")) digits = digits.replace(",", "");
            else if (digits.matches("[0-9]{1,3}(\\.[0-9]{3})+")) digits = digits.replace(".", "");
            else if (digits.matches("[0-9]+[.,]0{1,2}")) digits = digits.replace(',', '.');
            else if (!digits.matches("[0-9]+")) return OptionalLong.empty();
            long value = new BigDecimal(digits).multiply(BigDecimal.valueOf(multiplier)).longValueExact();
            return value > 0 && value <= max ? OptionalLong.of(value) : OptionalLong.empty();
        } catch (IllegalArgumentException | ArithmeticException e) { return OptionalLong.empty(); }
    }
}

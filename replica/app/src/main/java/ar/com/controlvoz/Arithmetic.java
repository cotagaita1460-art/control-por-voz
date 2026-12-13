package ar.com.controlvoz;

/** Gramática limitada: suma, producto, signo y paréntesis; % es resto. */
final class Arithmetic {
    private final String input;
    private int position;
    private Arithmetic(String text) { input = text.replace(',', '.').replaceAll("\\s+", ""); }
    static double calculate(String text) {
        if (text.length() > 256 || !text.matches("[0-9+*/().,%\\s-]+") || java.util.regex.Pattern.compile("[0-9.,]\\s+[0-9.,]").matcher(text).find()) throw new IllegalArgumentException();
        Arithmetic parser = new Arithmetic(text);
        double value = parser.sum();
        if (parser.position != parser.input.length() || !Double.isFinite(value)) throw new IllegalArgumentException();
        return value;
    }
    private boolean take(char c) {
        if (position < input.length() && input.charAt(position) == c) { position++; return true; }
        return false;
    }
    private double sum() {
        double value = product();
        while (true) { if (take('+')) value += product(); else if (take('-')) value -= product(); else return value; }
    }
    private double product() {
        double value = atom();
        while (true) {
            if (take('*')) value *= atom(); else if (take('/')) value /= atom(); else if (take('%')) value %= atom(); else return value;
        }
    }
    private double atom() {
        if (take('+')) return atom();
        if (take('-')) return -atom();
        if (take('(')) { double value = sum(); if (!take(')')) throw new IllegalArgumentException(); return value; }
        int start = position;
        while (position < input.length() && (Character.isDigit(input.charAt(position)) || input.charAt(position) == '.')) position++;
        return Double.parseDouble(input.substring(start, position));
    }
    public static void main(String[] args) {
        if (calculate("2*(3+4)-5%2") != 13 || calculate("1,5 + -0.5") != 1) throw new AssertionError();
        for (String invalid : new String[]{"1/0", "1+", "(2", "2 3", "java()", "1..2"}) {
            try { calculate(invalid); throw new AssertionError(invalid); } catch (IllegalArgumentException expected) { }
        }
        System.out.println("Arithmetic: OK");
    }
}

package ar.com.controlvoz;

final class WordRange {
    static int[] find(String text, int lo, int hi, int count, boolean previous) {
        // shortcut: palabras separadas por espacios, usar BreakIterator si se necesitan límites lingüísticos.
        for (int i = 0; i < count && (previous ? lo > 0 : hi < text.length()); i++) {
            if (previous) {
                while (lo > 0 && Character.isWhitespace(text.charAt(lo - 1))) lo--;
                while (lo > 0 && !Character.isWhitespace(text.charAt(lo - 1))) lo--;
            } else {
                while (hi < text.length() && Character.isWhitespace(text.charAt(hi))) hi++;
                while (hi < text.length() && !Character.isWhitespace(text.charAt(hi))) hi++;
            }
        }
        return new int[]{lo, hi};
    }
    public static void main(String[] args) {
        if (find("uno dos tres", 7, 7, 1, true)[0] != 4
                || find("uno dos tres", 3, 3, 2, false)[1] != 12
                || find("uno", 3, 3, Integer.MAX_VALUE, true)[0] != 0
                || find("", 0, 0, 1, false)[1] != 0) throw new AssertionError();
        System.out.println("WordRange: OK");
    }
}

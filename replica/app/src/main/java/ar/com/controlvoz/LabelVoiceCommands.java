package ar.com.controlvoz;

import java.text.Normalizer;
import java.util.Locale;

/** Clasifica órdenes locales de etiquetas sin confundir mostrar con ocultar. */
final class LabelVoiceCommands {
    enum Action { NONE, SHOW, HIDE }

    private static final String TARGET = "(?:(?:todas )?(?:las )?|los )?(?:etiquetas?|numeros?)(?:(?: de| en) (?:la )?pantalla)?(?:[, ]+por favor)?";
    private static final String SHOW_VERB = "(?:mostrar|muestra|mostra|mostrame|muestrame|mostrarme)";
    private static final String HIDE_VERB = "(?:ocultar|oculta|ocultame|esconder|esconde|escondeme|quita|quitar|saca|sacar|desactivar|desactiva)";

    private LabelVoiceCommands() { }

    static Action classify(String raw) {
        String command = normalize(raw).replaceFirst("^(?:(?:oye|che) )?hermes[, ]+", "");
        String courtesy = "(?:por favor[, ]+)?";
        if (command.matches("^" + courtesy + HIDE_VERB + " " + TARGET + "$"
                ) || command.matches("^" + courtesy + "(?:no (?:me )?|(?:deja|dejar) de )" + SHOW_VERB + " " + TARGET + "$")) {
            return Action.HIDE;
        }
        if (command.matches("^" + courtesy + SHOW_VERB + " " + TARGET + "$")) return Action.SHOW;
        return Action.NONE;
    }

    private static String normalize(String text) {
        if (text == null) return "";
        return Normalizer.normalize(text.toLowerCase(Locale.ROOT).trim(), Normalizer.Form.NFD)
                .replaceAll("\\p{M}+", "")
                .replaceAll("[\\s.,!?¿¡;:]+$", "")
                .replaceAll("\\s+", " ")
                .trim();
    }
}

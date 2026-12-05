package ar.edu.utn.frba.dds.vistas;

import java.math.BigDecimal;

public class Formato {

    public static String texto(String valor){
        if(valor == null || valor.isBlank()) return "—";
        String t = valor.replace('_',' ').toLowerCase();
        return Character.toUpperCase(t.charAt(0)) + t.substring(1);
    }

    public static String fecha(String iso){
        if(iso == null || iso.isBlank()) return "—";
        String[] p = iso.split("-");
        return p.length == 3 ? p[2] + "/" + p[1] + "/" + p[0] : iso;
    }

    public static String cantidad(BigDecimal cantidad, String unidad){
        String n = cantidad == null ? "?":
        cantidad.stripTrailingZeros().toPlainString();
        return n + " " + texto(unidad).toLowerCase();
    }

    //clase css del badge segun el estado
    public static String badge(String estado){
        if(estado == null) return "badge-pendiente";
        return switch(estado) {
            case "En depósito" -> "badge-pendiente";
            case "Vencida" -> "badge-vencida";
            default -> "badge-asignada";
        };
    }

    public static String algoritmo(String clave) {
        if (clave == null || clave.isBlank()) return "—";

        return switch (clave) {
            case "COMPATIBILIDAD" -> "Compatibilidad";
            case "SUBATENDIDOS" -> "Sub-atendidos";
            default -> texto(clave);
        };
    }

    public static String estadoLogistica(String estado) {
        if (estado == null || estado.isBlank()) return "Sin estado";

        return switch (estado) {
            case "DISPONIBLE" -> "Disponible";
            case "RUTA_ASIGNADA" -> "Ruta asignada";
            case "EN_MANTENIMIENTO" -> "En mantenimiento";
            case "REALIZANDO_ENTREGAS" -> "Realizando entregas";
            default -> texto(estado);
        };
    }

    public static String badgeLogistica(String estado) {
        if (estado == null || estado.isBlank()) return "badge-sin-estado";

        return switch (estado) {
            case "DISPONIBLE" -> "badge-disponible";
            case "RUTA_ASIGNADA" -> "badge-ruta";
            case "EN_MANTENIMIENTO" -> "badge-mantenimiento";
            case "REALIZANDO_ENTREGAS" -> "badge-entregas";
            default -> "badge-sin-estado";
        };
    }

    public static String estadoNecesidad(String estado){
        if(estado == null || estado.isBlank()) return "—";

        return switch (estado.toLowerCase()){
            case "en_preparacion" -> "En preparación";
            default -> texto(estado);
        };

    }

    public static String estadoEntrega(String estado) {
        if (estado == null || estado.isBlank()) return "—";

        return switch (estado) {
            case "PENDIENTE" -> "Pendiente";
            case "EN_TRASLADO" -> "En traslado";
            case "ENTREGADA" -> "Entregada";
            case "NO_RECIBIDA" -> "No recibida";
            case "FALLIDA" -> "Fallida";
            default -> texto(estado);
        };
    }

    // clase css del color (están en beneficiarios.css)
    public static String badgeEntrega(String estado) {
        if (estado == null) return "badge-pending";

        return switch (estado) {
            case "ENTREGADA" -> "badge-done";
            case "EN_TRASLADO" -> "badge-info";
            default -> "badge-pending";
        };
    }

    // "KILOGRAMOS" -> "kilogramos"
    public static String unidad(String unidad) {
        return texto(unidad).toLowerCase();
    }
}


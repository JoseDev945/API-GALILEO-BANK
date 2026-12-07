package com.galileobank.identity.domain;

/** Lo que se sabe de un dispositivo: un nombre legible y si es un teléfono. */
public record DeviceInfo(String name, boolean mobile) {

    public static final DeviceInfo UNKNOWN = new DeviceInfo("Dispositivo desconocido", false);

    /**
     * Deduce el dispositivo a partir de la cabecera {@code User-Agent}.
     *
     * <p>El nombre sale de un vocabulario fijo (navegador y sistema conocidos): el texto del cliente nunca se copia,
     * así no se puede inyectar nada en la lista de dispositivos. Es una pista para que el cliente reconozca sus
     * sesiones, no una identificación fiable: el {@code User-Agent} lo controla quien llama.
     */
    public static DeviceInfo fromUserAgent(String userAgent) {
        if (userAgent == null || userAgent.isBlank()) {
            return UNKNOWN;
        }
        String ua = userAgent.length() > MAX_UA ? userAgent.substring(0, MAX_UA) : userAgent;
        ua = ua.toLowerCase(java.util.Locale.ROOT);
        String os = operatingSystem(ua);
        String browser = browser(ua);
        boolean mobile = "Android".equals(os) || "iOS".equals(os);
        if (browser != null && os != null) {
            return new DeviceInfo(browser + " en " + os, mobile);
        }
        if (browser != null) {
            return new DeviceInfo(browser, false);
        }
        return os != null ? new DeviceInfo("Dispositivo " + os, mobile) : UNKNOWN;
    }

    private static final int MAX_UA = 300;

    private static String operatingSystem(String ua) {
        if (ua.contains("android")) {
            return "Android";
        }
        if (ua.contains("iphone") || ua.contains("ipad") || ua.contains("ipod")) {
            return "iOS";
        }
        if (ua.contains("windows")) {
            return "Windows";
        }
        if (ua.contains("cros")) {
            return "ChromeOS";
        }
        if (ua.contains("macintosh") || ua.contains("mac os x")) {
            return "macOS";
        }
        return ua.contains("linux") ? "Linux" : null;
    }

    private static String browser(String ua) {
        if (ua.contains("edg/") || ua.contains("edge/") || ua.contains("edga/") || ua.contains("edgios/")) {
            return "Edge";
        }
        if (ua.contains("opr/") || ua.contains("opera")) {
            return "Opera";
        }
        if (ua.contains("firefox/") || ua.contains("fxios/")) {
            return "Firefox";
        }
        if (ua.contains("samsungbrowser/")) {
            return "Samsung Internet";
        }
        if (ua.contains("chrome/") || ua.contains("crios/")) {
            return "Chrome";
        }
        return ua.contains("safari/") ? "Safari" : null;
    }
}

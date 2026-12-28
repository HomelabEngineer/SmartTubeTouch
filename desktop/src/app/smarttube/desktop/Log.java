package app.smarttube.desktop;

final class Log {
    private static final boolean DEBUG = Boolean.getBoolean("smarttube.debug");

    private Log() {
    }

    static void debug(String message, Throwable error) {
        if (DEBUG) {
            System.err.println(message + ": " + error);
            if (error != null) {
                error.printStackTrace();
            }
        }
    }

    /** Short and readable, for the screen */
    static String describe(Throwable error) {
        Throwable cause = error;
        while (cause.getCause() != null && cause.getCause() != cause) {
            cause = cause.getCause();
        }
        if (cause instanceof java.net.UnknownHostException || cause instanceof java.net.ConnectException || cause instanceof java.net.SocketTimeoutException) {
            return "Can't reach YouTube. Check the connection.";
        }
        return cause.getMessage() != null ? cause.getMessage() : cause.getClass().getSimpleName();
    }
}

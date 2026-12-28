package co.proxychecker.cli;

/** A proxy list supplied as a file name or as standard input on the command line. */
final class InputSource {

    private final String argument;

    InputSource(String argument) {
        this.argument = argument;
    }

    boolean isStandardInput() {
        return "-".equals(argument);
    }

    String getDisplayName() {
        return isStandardInput() ? "standard input" : argument;
    }

    String getArgument() {
        return argument;
    }
}

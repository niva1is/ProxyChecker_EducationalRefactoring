package co.proxychecker.cli;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import co.proxychecker.components.entities.ProxyType;

class CliOptionsCharacterizationTest {

    @ParameterizedTest(name = "inline input value = {0}")
    @ValueSource(booleans = {true, false})
    void acceptsBothLongInputValueForms(boolean inline) throws CliOptions.UsageException {
        String[] args = inline ? new String[] {"--input=first.txt"} : new String[] {"--input", "first.txt"};

        assertEquals(List.of("first.txt"), CliOptions.parse(args).getInputs());
    }

    @Test
    void mixedInputFormsKeepTheirOrderAndDoNotConsumeNextFlag() throws CliOptions.UsageException {
        CliOptions options = CliOptions.parse(new String[] {
                "first.txt", "-i", "second.txt", "--input=third.txt", "--quiet"
        });

        assertAll(
                () -> assertEquals(List.of("first.txt", "second.txt", "third.txt"), options.getInputs()),
                () -> assertTrue(options.isQuiet()));
    }

    @Test
    void acceptsPositionalDashAsStandardInput() throws CliOptions.UsageException {
        assertEquals(List.of("-"), CliOptions.parse(new String[] {"-"}).getInputs());
    }

    @Test
    void inputAtEndRequiresAValue() {
        assertUsageMessage("option '--input' requires a value", "--input");
    }

    @Test
    void emptyInlineFormatIsInvalid() {
        assertUsageMessage("invalid format '' (expected txt or csv)", "-i", "first.txt", "--format=");
    }

    @Test
    void quietWithoutInputIsInvalid() {
        assertUsageMessage("no input given (use -i <file>, or -i - for standard input)", "--quiet");
    }

    @Test
    void helpNeedsNoInput() throws CliOptions.UsageException {
        assertTrue(CliOptions.parse(new String[] {"--help"}).isHelp());
    }

    @Test
    void cliMarkerDoesNotCountAgainstStandaloneVersion() throws CliOptions.UsageException {
        assertTrue(CliOptions.parse(new String[] {"--cli", "--version"}).isVersion());
    }

    @Test
    void versionCannotBeCombinedWithHelp() {
        assertUsageMessage("-V/--version shows the version and can't be combined with other options"
                + " (did you mean -v/--verbose?)", "--version", "--help");
    }

    @Test
    void conflictingVerbosityReturnsUsageBeforeReadingExplicitStdin() {
        InputStream stdin = mock(InputStream.class);
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        ByteArrayOutputStream errors = new ByteArrayOutputStream();

        try (PrintStream stdout = new PrintStream(output, false, StandardCharsets.UTF_8);
             PrintStream stderr = new PrintStream(errors, false, StandardCharsets.UTF_8)) {
            Cli cli = new Cli(stdin, stdout, stderr, false, 5000);
            int exit = cli.run(new String[] {"--verbose", "--quiet", "-i", "-"});

            assertAll(
                    () -> assertEquals(Cli.EXIT_USAGE, exit),
                    () -> assertTrue(errors.toString(StandardCharsets.UTF_8)
                            .contains("-v/--verbose and -q/--quiet can't be used together")),
                    () -> assertEquals(0, output.size()),
                    () -> verifyNoInteractions(stdin));
        }
    }

    @Test
    void rejectsUnknownOptionEvenWithValidInput() {
        assertUsageMessage("unknown option '--bogus'", "--bogus", "-i", "-");
    }

    @Test
    void consecutiveInlineOptionsDoNotShiftArgumentsAndExplicitFormatWins() throws CliOptions.UsageException {
        CliOptions options = CliOptions.parse(new String[] {
                "--output=out.csv", "--format=txt", "--type=socks5", "--threads=4",
                "--my-ip=192.0.2.1", "--api-url=http://judge.example/", "proxies.txt"
        });

        assertAll(
                () -> assertEquals("out.csv", options.getOutput()),
                () -> assertEquals(CliOptions.Format.TXT, options.getFormat()),
                () -> assertEquals(ProxyType.SOCKS5, options.getType()),
                () -> assertEquals(4, options.getThreads()),
                () -> assertEquals("192.0.2.1", options.getMyIp()),
                () -> assertEquals("http://judge.example/", options.getApiUrl()),
                () -> assertEquals(List.of("proxies.txt"), options.getInputs()));
    }

    private static void assertUsageMessage(String expected, String... args) {
        CliOptions.UsageException failure = assertThrows(CliOptions.UsageException.class,
                () -> CliOptions.parse(args));
        assertEquals(expected, failure.getMessage());
    }
}

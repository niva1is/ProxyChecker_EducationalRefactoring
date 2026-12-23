package co.proxychecker.core;

import java.io.BufferedReader;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.BiConsumer;

/** Imports proxy lists from multiple files without depending on JavaFX. */
public final class ProxyFileImporter {

    private ProxyFileImporter() {
    }

    /**
     * Returns new proxies in file order without modifying the existing collection.
     * Reports each read error before proceeding to the next file.
     */
    public static List<String> importFiles(List<File> files, Collection<String> existing,
            BiConsumer<File, IOException> onError) {
        Set<String> known = new HashSet<>(existing);
        List<String> added = new ArrayList<>();
        for (File file : files) {
            try (BufferedReader reader = Files.newBufferedReader(file.toPath(), StandardCharsets.UTF_8)) {
                added.addAll(ProxyListReader.readNewProxies(reader, known));
            } catch (IOException e) {
                onError.accept(file, e);
            }
        }
        return added;
    }
}

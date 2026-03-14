package com.pumapunku.pet.test.util;

import java.io.*;
import java.net.URL;
import java.nio.file.*;

/**
 * Utility for loading test fixture files (images, documents) from the classpath
 * and converting them to {@link File} references that REST Assured can attach
 * as multipart parts.
 *
 * <p>Fixture files live under {@code src/test/resources/fixtures/} and are
 * automatically included on the test classpath by Gradle.</p>
 *
 * <h3>Usage</h3>
 * <pre>
 * File img = FixtureLoader.fromClasspath("fixtures/test-image.jpg");
 * given().multiPart("files", img, "image/jpeg") ...
 * </pre>
 */
public final class FixtureLoader {

    private FixtureLoader() {}

    /**
     * Returns a {@link File} for the classpath resource at {@code classpathPath}.
     *
     * <p>If the resource is inside a JAR (test execution via fat-jar), the bytes
     * are copied to a temporary file so REST Assured can read its length and stream
     * it correctly.</p>
     *
     * @param classpathPath path relative to the classpath root, e.g.
     *                      {@code "fixtures/test-image.jpg"}
     * @return a readable {@link File}
     * @throws IllegalArgumentException if the resource is not found on the classpath
     * @throws UncheckedIOException     if the copy to a temp file fails
     */
    public static File fromClasspath(String classpathPath) {
        URL url = FixtureLoader.class.getClassLoader().getResource(classpathPath);
        if (url == null) {
            throw new IllegalArgumentException(
                    "Fixture not found on classpath: " + classpathPath
                            + " — make sure the file exists under src/test/resources/");
        }

        // If it's a plain file on disk (most Gradle test runs), use it directly.
        if ("file".equals(url.getProtocol())) {
            try {
                return new File(url.toURI());
            } catch (Exception e) {
                throw new UncheckedIOException("Cannot convert URL to File: " + url,
                        new IOException(e));
            }
        }

        // Fallback: extract to a temp file (fat-jar / nested classpath scenarios).
        try {
            String[] parts     = classpathPath.split("/");
            String   filename  = parts[parts.length - 1];
            int      dotIndex  = filename.lastIndexOf('.');
            String   prefix    = dotIndex > 0 ? filename.substring(0, dotIndex) : filename;
            String   suffix    = dotIndex > 0 ? filename.substring(dotIndex)    : ".tmp";

            Path tmp = Files.createTempFile("fixture-" + prefix + "-", suffix);
            tmp.toFile().deleteOnExit();

            try (InputStream in = url.openStream()) {
                Files.copy(in, tmp, StandardCopyOption.REPLACE_EXISTING);
            }
            return tmp.toFile();
        } catch (IOException e) {
            throw new UncheckedIOException("Failed to extract classpath fixture to temp file: "
                    + classpathPath, e);
        }
    }

    /**
     * Convenience overload: loads a file from the {@code fixtures/} directory
     * by bare filename.
     *
     * <pre>File img = FixtureLoader.fixture("test-image.jpg");</pre>
     */
    public static File fixture(String filename) {
        return fromClasspath("fixtures/" + filename);
    }
}

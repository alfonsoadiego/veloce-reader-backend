package com.veloce.reader.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import jakarta.annotation.PostConstruct;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;
import java.util.concurrent.TimeUnit;

/**
 * Service for converting ebook formats to EPUB using Calibre's ebook-convert CLI.
 * <p>
 * Supports converting MOBI, AZW, AZW3, FB2, LIT, PDB, and other formats to EPUB.
 * Requires Calibre to be installed on the system (ebook-convert binary).
 * <p>
 * If Calibre is not available, conversion requests will throw an exception.
 * The service gracefully detects availability at startup and logs a warning if missing.
 */
@Service
@Slf4j
public class EbookConversionService {

    /**
     * MIME types that can be converted to EPUB.
     */
    private static final Set<String> CONVERTIBLE_TYPES = Set.of(
            "application/x-mobipocket-ebook",   // .mobi
            "application/x-mobi8-ebook",        // .azw3/kf8
            "application/vnd.amazon.ebook",     // .azw
            "application/vnd.amazon.mobi8-ebook", // .azw3
            "application/x-fictionbook+xml",    // .fb2
            "application/x-fb2+xml",            // .fb2 alt
            "application/x-cbz",                // .cbz (comic)
            "application/x-cbr",                // .cbr (comic)
            "application/pdf",                  // .pdf (lossy but possible)
            "application/rtf",                  // .rtf
            "text/rtf",                         // .rtf alt
            "application/msword",               // .doc
            "application/vnd.openxmlformats-officedocument.wordprocessingml.document" // .docx
    );

    /**
     * Common MOBI-family MIME types (the most frequent conversion case from OPDS).
     */
    private static final Set<String> MOBI_FAMILY_TYPES = Set.of(
            "application/x-mobipocket-ebook",
            "application/x-mobi8-ebook",
            "application/vnd.amazon.ebook",
            "application/vnd.amazon.mobi8-ebook"
    );

    @Value("${veloce.conversion.ebook-convert-path:ebook-convert}")
    private String ebookConvertPath;

    @Value("${veloce.conversion.timeout-seconds:120}")
    private int timeoutSeconds;

    @Value("${veloce.conversion.enabled:true}")
    private boolean conversionEnabled;

    private boolean calibreAvailable;

    @PostConstruct
    void checkCalibreAvailability() {
        if (!conversionEnabled) {
            log.info("Ebook conversion is disabled via configuration");
            calibreAvailable = false;
            return;
        }

        try {
            ProcessBuilder pb = new ProcessBuilder(ebookConvertPath, "--version");
            pb.redirectErrorStream(true);
            Process process = pb.start();
            boolean finished = process.waitFor(10, TimeUnit.SECONDS);
            if (finished && process.exitValue() == 0) {
                String output = new String(process.getInputStream().readAllBytes()).trim();
                log.info("Calibre ebook-convert available: {}", output);
                calibreAvailable = true;
            } else {
                log.warn("ebook-convert found but returned non-zero exit code. Conversion disabled.");
                calibreAvailable = false;
            }
        } catch (IOException e) {
            log.warn("Calibre ebook-convert not found at '{}'. Format conversion (MOBI→EPUB) will not be available. " +
                    "Install Calibre to enable: apt install calibre", ebookConvertPath);
            calibreAvailable = false;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            calibreAvailable = false;
        }
    }

    /**
     * Checks if Calibre is available for conversions.
     *
     * @return true if ebook-convert is available and conversion is enabled
     */
    public boolean isAvailable() {
        return calibreAvailable && conversionEnabled;
    }

    /**
     * Checks if the given MIME type can be converted to EPUB.
     *
     * @param mimeType the MIME type to check
     * @return true if conversion is possible (Calibre available + type supported)
     */
    public boolean canConvert(String mimeType) {
        if (!isAvailable() || mimeType == null) {
            return false;
        }
        String normalized = mimeType.toLowerCase().split(";")[0].trim();
        return CONVERTIBLE_TYPES.contains(normalized);
    }

    /**
     * Checks if the given MIME type is a MOBI-family format.
     *
     * @param mimeType the MIME type to check
     * @return true if it's MOBI, AZW, AZW3, etc.
     */
    public static boolean isMobiFamily(String mimeType) {
        if (mimeType == null) return false;
        String normalized = mimeType.toLowerCase().split(";")[0].trim();
        return MOBI_FAMILY_TYPES.contains(normalized);
    }

    /**
     * Converts an ebook from its source format to EPUB.
     *
     * @param sourceData     the raw bytes of the source ebook
     * @param sourceFilename filename with extension (e.g., "book.mobi") — used to determine input format
     * @return the converted EPUB bytes
     * @throws EbookConversionException if conversion fails or Calibre is not available
     */
    public byte[] convertToEpub(byte[] sourceData, String sourceFilename) {
        if (!isAvailable()) {
            throw new EbookConversionException(
                    "Ebook conversion is not available. Install Calibre (apt install calibre) to enable MOBI→EPUB conversion.");
        }

        Path tempDir = null;
        try {
            tempDir = Files.createTempDirectory("veloce-convert-");
            Path inputFile = tempDir.resolve(sourceFilename);
            Path outputFile = tempDir.resolve(
                    sourceFilename.replaceAll("\\.[^.]+$", "") + ".epub");

            // Write source to temp file
            Files.write(inputFile, sourceData);

            log.info("Converting {} to EPUB ({} bytes)...", sourceFilename, sourceData.length);

            // Run ebook-convert
            ProcessBuilder pb = new ProcessBuilder(
                    ebookConvertPath,
                    inputFile.toAbsolutePath().toString(),
                    outputFile.toAbsolutePath().toString()
            );
            pb.redirectErrorStream(true);
            Process process = pb.start();

            boolean finished = process.waitFor(timeoutSeconds, TimeUnit.SECONDS);
            String output = new String(process.getInputStream().readAllBytes());

            if (!finished) {
                process.destroyForcibly();
                throw new EbookConversionException(
                        "Conversion timed out after " + timeoutSeconds + "s for: " + sourceFilename);
            }

            if (process.exitValue() != 0) {
                log.error("ebook-convert failed for {}: {}", sourceFilename, output);
                throw new EbookConversionException(
                        "Conversion failed for " + sourceFilename + ": " + output.substring(0, Math.min(output.length(), 500)));
            }

            if (!Files.exists(outputFile)) {
                throw new EbookConversionException(
                        "Conversion produced no output file for: " + sourceFilename);
            }

            byte[] epubData = Files.readAllBytes(outputFile);
            log.info("Converted {} → EPUB successfully ({} → {} bytes)",
                    sourceFilename, sourceData.length, epubData.length);

            return epubData;

        } catch (EbookConversionException e) {
            throw e;
        } catch (IOException e) {
            throw new EbookConversionException("I/O error during conversion of " + sourceFilename + ": " + e.getMessage(), e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new EbookConversionException("Conversion interrupted for: " + sourceFilename, e);
        } finally {
            // Clean up temp files
            if (tempDir != null) {
                try {
                    Files.walk(tempDir)
                            .sorted(java.util.Comparator.reverseOrder())
                            .forEach(path -> {
                                try {
                                    Files.deleteIfExists(path);
                                } catch (IOException ignored) {
                                }
                            });
                } catch (IOException ignored) {
                }
            }
        }
    }

    /**
     * Returns the appropriate file extension for a MIME type.
     *
     * @param mimeType MIME type
     * @return file extension including the dot (e.g., ".mobi")
     */
    public static String extensionForMimeType(String mimeType) {
        if (mimeType == null) return ".bin";
        String normalized = mimeType.toLowerCase().split(";")[0].trim();
        return switch (normalized) {
            case "application/x-mobipocket-ebook" -> ".mobi";
            case "application/x-mobi8-ebook", "application/vnd.amazon.mobi8-ebook" -> ".azw3";
            case "application/vnd.amazon.ebook" -> ".azw";
            case "application/x-fictionbook+xml", "application/x-fb2+xml" -> ".fb2";
            case "application/x-cbz" -> ".cbz";
            case "application/x-cbr" -> ".cbr";
            case "application/pdf" -> ".pdf";
            case "application/rtf", "text/rtf" -> ".rtf";
            case "application/msword" -> ".doc";
            case "application/vnd.openxmlformats-officedocument.wordprocessingml.document" -> ".docx";
            default -> ".bin";
        };
    }

    /**
     * Exception thrown when ebook conversion fails.
     */
    public static class EbookConversionException extends RuntimeException {
        public EbookConversionException(String message) {
            super(message);
        }

        public EbookConversionException(String message, Throwable cause) {
            super(message, cause);
        }
    }
}

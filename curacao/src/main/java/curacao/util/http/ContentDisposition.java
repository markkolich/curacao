/*
 * Copyright (c) 2027 Mark S. Kolich
 * https://mark.koli.ch
 *
 * Permission is hereby granted, free of charge, to any person
 * obtaining a copy of this software and associated documentation
 * files (the "Software"), to deal in the Software without
 * restriction, including without limitation the rights to use,
 * copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the
 * Software is furnished to do so, subject to the following
 * conditions:
 *
 * The above copyright notice and this permission notice shall be
 * included in all copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND,
 * EXPRESS OR IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES
 * OF MERCHANTABILITY, FITNESS FOR A PARTICULAR PURPOSE AND
 * NONINFRINGEMENT. IN NO EVENT SHALL THE AUTHORS OR COPYRIGHT
 * HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER LIABILITY,
 * WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING
 * FROM, OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR
 * OTHER DEALINGS IN THE SOFTWARE.
 */

package curacao.util.http;

import com.google.common.net.HttpHeaders;
import org.apache.commons.io.FilenameUtils;
import org.apache.commons.lang3.StringUtils;

import javax.annotation.Nullable;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.function.Supplier;

import static com.google.common.base.Preconditions.checkNotNull;

/**
 * Builds a well-formed {@link HttpHeaders#CONTENT_DISPOSITION} response header (RFC 6266): a disposition
 * type, an optional {@code name} (for {@code form-data}) and an optional file name with its extension.
 *
 * <p>The file name goes out twice. {@code filename} is reduced to letters, digits, {@code -} and {@code _}
 * (runs of anything else become one {@code _}), so every client can use it. {@code filename*} (RFC 8187)
 * carries the name exactly as given, UTF-8 and percent-encoded, which current browsers prefer:
 *
 * <pre>
 *   attachment; filename="Q3_report.pdf"; filename*=UTF-8''Q3%20report.pdf
 * </pre>
 */
public final class ContentDisposition {

    public enum DispositionType {

        INLINE("inline"),
        ATTACHMENT("attachment"),
        FORM_DATA("form-data");

        private final String type_;

        DispositionType(
                final String type) {
            type_ = checkNotNull(type, "Content disposition type cannot be null.");
        }

        public String getType() {
            return type_;
        }

    }

    private static final String EXTENSION_PDF = "pdf";
    private static final String EXTENSION_CSV = "csv";
    private static final String EXTENSION_XLSX = "xlsx";
    private static final String EXTENSION_ZIP = "zip";

    /**
     * What the plain {@code filename} keeps; runs of anything else become one {@code _}.
     */
    private static final String UNSAFE_FILE_NAME_CHARACTERS = "[^a-zA-Z0-9-_]+";

    /**
     * RFC 8187 {@code attr-char}s (ASCII letters, digits and these symbols), which {@code filename*} carries as
     * they are; every other byte is percent-encoded.
     */
    private static final String ATTR_CHARS = "abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789"
            + "!#$&+-.^_`|~";

    private final DispositionType type_;

    private final Supplier<String> nameSupplier_;

    private final Supplier<String> fileNameSupplier_;
    private final Supplier<String> fileExtensionSupplier_;

    private ContentDisposition(
            final DispositionType type,
            @Nullable final Supplier<String> nameSupplier,
            @Nullable final Supplier<String> fileNameSupplier,
            @Nullable final Supplier<String> fileExtensionSupplier) {
        type_ = checkNotNull(type, "Content disposition type cannot be null.");

        nameSupplier_ = nameSupplier;

        fileNameSupplier_ = fileNameSupplier;
        fileExtensionSupplier_ = fileExtensionSupplier;
    }

    /**
     * Returns a well-formed content disposition that can be used within
     * an {@link HttpHeaders#CONTENT_DISPOSITION} HTTP response header.
     */
    public String getHeader() {
        final StringBuilder sb = new StringBuilder(type_.getType());

        final String name = (nameSupplier_ != null) ? nameSupplier_.get() : null;
        if (StringUtils.isNotBlank(name)) {
            sb.append("; name=\"").append(quoted(name)).append('"');
        }

        final String fileName = (fileNameSupplier_ != null) ? fileNameSupplier_.get() : null;
        if (StringUtils.isNotBlank(fileName)) {
            final String fileExtension = (fileExtensionSupplier_ != null) ? fileExtensionSupplier_.get() : null;
            final String suffix = StringUtils.isNotBlank(fileExtension)
                    ? "." + (fileExtension.startsWith(".") ? fileExtension.substring(1) : fileExtension)
                    : "";
            final String sanitizedFileName = fileName.replaceAll(UNSAFE_FILE_NAME_CHARACTERS, "_");
            sb.append("; filename=\"").append(sanitizedFileName).append(quoted(suffix)).append('"');
            sb.append("; filename*=UTF-8''").append(encoded(fileName + suffix));
        }

        return sb.toString();
    }

    @Override
    public String toString() {
        return getHeader();
    }

    /**
     * A value made safe inside a quoted string: quotes and backslashes escaped, line breaks (which
     * could end the header) dropped.
     */
    private static String quoted(
            final String value) {
        return value.replace("\r", "")
                .replace("\n", "")
                .replace("\\", "\\\\")
                .replace("\"", "\\\"");
    }

    /**
     * A value as RFC 8187 {@code value-chars}: UTF-8, with every byte that isn't an {@code attr-char}
     * percent-encoded.
     */
    private static String encoded(
            final String value) {
        final StringBuilder sb = new StringBuilder(value.length() * 3);
        for (final byte b : value.getBytes(StandardCharsets.UTF_8)) {
            final int c = b & 0xFF;
            if (ATTR_CHARS.indexOf(c) >= 0) {
                sb.append((char) c);
            } else {
                sb.append('%').append(String.format(Locale.ROOT, "%02X", c));
            }
        }

        return sb.toString();
    }

    public static final class Builder {

        private DispositionType type_;

        private Supplier<String> nameSupplier_;

        private Supplier<String> fileNameSupplier_;
        private Supplier<String> fileExtensionSupplier_;

        public Builder setType(
                final DispositionType type) {
            type_ = type;
            return this;
        }

        public Builder setNameSupplier(
                @Nullable final Supplier<String> nameSupplier) {
            nameSupplier_ = nameSupplier;
            return this;
        }

        public Builder setName(
                @Nullable final String name) {
            return setNameSupplier(() -> name);
        }

        public Builder setFileNameSupplier(
                @Nullable final Supplier<String> fileNameSupplier) {
            fileNameSupplier_ = fileNameSupplier;
            return this;
        }

        /**
         * Sets the filename, without the dot-extension. Use {@link FilenameUtils#getBaseName(String)}
         * if you need to extract just the name from an existing filename string prior to calling this
         * method.
         */
        public Builder setFileName(
                @Nullable final String fileName) {
            return setFileNameSupplier(() -> fileName);
        }

        public Builder setFileExtensionSupplier(
                @Nullable final Supplier<String> fileExtensionSupplier) {
            fileExtensionSupplier_ = fileExtensionSupplier;
            return this;
        }

        /**
         * Sets the file extension, with or without the leading dot. If the provided extension
         * string contains a leading dot (e.g., {@code .txt}), then the dot is removed ensuring
         * that the generated content disposition string does not contain two-dots before the
         * extension.
         */
        public Builder setFileExtension(
                @Nullable final String fileExtension) {
            return setFileExtensionSupplier(() -> fileExtension);
        }

        public ContentDisposition build() {
            checkNotNull(type_, "Content disposition type cannot be null.");

            return new ContentDisposition(type_, nameSupplier_, fileNameSupplier_, fileExtensionSupplier_);
        }

        // Helpers

        public static Builder pdf() {
            return pdf(DispositionType.INLINE);
        }

        public static Builder pdf(
                final DispositionType type) {
            checkNotNull(type, "Content disposition type cannot be null.");

            return new Builder()
                    .setType(type)
                    .setFileExtension(EXTENSION_PDF);
        }

        public static Builder csv() {
            return csv(DispositionType.ATTACHMENT);
        }

        public static Builder csv(
                final DispositionType type) {
            checkNotNull(type, "Content disposition type cannot be null.");

            return new Builder()
                    .setType(type)
                    .setFileExtension(EXTENSION_CSV);
        }

        public static Builder xlsx() {
            return xlsx(DispositionType.ATTACHMENT);
        }

        public static Builder xlsx(
                final DispositionType type) {
            checkNotNull(type, "Content disposition type cannot be null.");

            return new Builder()
                    .setType(type)
                    .setFileExtension(EXTENSION_XLSX);
        }

        public static Builder zip() {
            return zip(DispositionType.ATTACHMENT);
        }

        public static Builder zip(
                final DispositionType type) {
            checkNotNull(type, "Content disposition type cannot be null.");

            return new Builder()
                    .setType(type)
                    .setFileExtension(EXTENSION_ZIP);
        }

    }

}

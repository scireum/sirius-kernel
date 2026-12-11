/*
 * Made with all the love in the world
 * by scireum in Stuttgart, Germany
 *
 * Copyright by scireum GmbH
 * https://www.scireum.de - info@scireum.de
 */

package sirius.kernel.nls;

import sirius.kernel.Classpath;
import sirius.kernel.Sirius;
import sirius.kernel.async.CallContext;
import sirius.kernel.async.ExecutionPoint;
import sirius.kernel.commons.AdvancedDateParser;
import sirius.kernel.commons.Amount;
import sirius.kernel.commons.Explain;
import sirius.kernel.commons.NumberFormat;
import sirius.kernel.commons.Strings;
import sirius.kernel.commons.TimeProvider;
import sirius.kernel.commons.Value;
import sirius.kernel.di.Injector;
import sirius.kernel.di.std.Part;
import sirius.kernel.health.Exceptions;
import sirius.kernel.timer.Timers;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.math.BigDecimal;
import java.net.URL;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.text.ParseException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoField;
import java.time.temporal.ChronoUnit;
import java.time.temporal.Temporal;
import java.util.Calendar;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;

/**
 * Native Language Support used by the framework.
 * <p>
 * This class provides a translation engine ({@link #get(String)}, {@link #safeGet(String, String, String)},
 * {@link #fmtr(String)}). It also provides access to the current language via {@link #getCurrentLanguage()} and to the
 * default language ({@link #getDefaultLanguage()}. Most of the methods come in two versions, one which accepts a
 * <tt>lang</tt> parameter and another which uses the currently active language.
 * <p>
 * Additionally, this class provides conversion methods to and from <tt>String</tt>. The most prominent ones are
 * {@link #toUserString(Object)} and {@link #toMachineString(Object)} along with their equivalent parse methods.
 * Although some conversions, especially <tt>toMachineString</tt> or <tt>formatSize</tt> are not language dependent,
 * those are kept in this class, to keep all conversion methods together.
 * <p>
 * <tt>Babelfish</tt> is used as translation engine and responsible for loading all provided .properties files.
 * <p>
 * <b>Configuration</b>
 * <ul>
 * <li><b>nls.defaultLanguage:</b> Sets the two-letter code used as default language</li>
 * </ul>
 *
 * @see Babelfish
 */

@SuppressWarnings("squid:S1192")
@Explain("String literals here have different semantics and are therefore duplicated.")
public class NLS {

    private static final Babelfish blubb = new Babelfish();

    private static String defaultLanguage;

    @Part
    private static TimeProvider timeProvider;

    private static final DateTimeFormatter MACHINE_DATE_TIME_FORMAT =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss", Locale.ENGLISH);
    private static final DateTimeFormatter MACHINE_DATE_FORMAT =
            DateTimeFormatter.ofPattern("yyyy-MM-dd", Locale.ENGLISH);
    private static final DateTimeFormatter MACHINE_PARSE_TIME_FORMAT =
            DateTimeFormatter.ofPattern("H:mm[:ss]", Locale.ENGLISH);
    private static final DateTimeFormatter MACHINE_FORMAT_TIME_FORMAT =
            DateTimeFormatter.ofPattern("HH:mm:ss", Locale.ENGLISH);
    private static final Map<String, DateTimeFormatter> fullDateTimeFormatters = new ConcurrentHashMap<>();
    private static final Map<String, DateTimeFormatter> dateTimeFormatters = new ConcurrentHashMap<>();
    private static final Map<String, DateTimeFormatter> dateFormatters = new ConcurrentHashMap<>();
    private static final Map<String, DateTimeFormatter> shortDateFormatters = new ConcurrentHashMap<>();
    private static final Map<String, DateTimeFormatter> timeFormatters = new ConcurrentHashMap<>();
    private static final Map<String, DateTimeFormatter> parseTimeFormatters = new ConcurrentHashMap<>();
    private static final Map<String, DateTimeFormatter> fullTimeFormatters = new ConcurrentHashMap<>();

    private static final String[] UNITS = {"Bytes", "KB", "MB", "GB", "TB", "PB"};

    private NLS() {
    }

    /**
     * Returns the currently active language as two-letter code.
     *
     * @return a two-letter code of the currently active language, as defined in
     * {@link sirius.kernel.async.CallContext#getLanguage()}
     */
    @Nonnull
    public static String getCurrentLanguage() {
        return CallContext.getCurrent().getLanguage();
    }

    /**
     * Returns the two-letter code of the default language. Provided via the config in {@code nls.defaultLanguage}
     * <p>
     * If this is set to "auto" the default language will be the system language.
     *
     * @return the language code of the default language
     */
    @Nonnull
    public static String getDefaultLanguage() {
        if (defaultLanguage != null) {
            return defaultLanguage;
        }

        return determineDefaultLanguage();
    }

    private static String determineDefaultLanguage() {
        if (defaultLanguage == null && Sirius.getSettings() != null) {
            defaultLanguage = Sirius.getSettings().getString("nls.defaultLanguage").toLowerCase();
            if ("auto".equals(defaultLanguage)) {
                defaultLanguage = getSystemLanguage();
            }
        }
        // Returns the default language or (for very early access we default to en)
        return defaultLanguage == null ? "en" : defaultLanguage;
    }

    /**
     * Returns the two-letter code of the fallback language. Provided via the {@link CallContext}. If the value is
     * empty, {@link NLS#getDefaultLanguage} is returned.
     *
     * @return the language code of the fallback language
     */
    @Nonnull
    public static String getFallbackLanguage() {
        String fallback = CallContext.getCurrent().getFallbackLanguage();
        if (Strings.isEmpty(fallback)) {
            return getDefaultLanguage();
        }

        return fallback;
    }

    /**
     * Overrides the default language as defined in the configuration ({@code nls.defaultLanguage}).
     * <p>
     * This can be used to enforce the system language. However, setting nls.defaultLanguage to 'auto' is
     * the recommended approach.
     *
     * @param language the two letter language code to use as default language.
     * @see #getSystemLanguage()
     */
    public static void setDefaultLanguage(String language) {
        defaultLanguage = language;
    }

    /**
     * Returns the two-letter code of the system language.
     * <p>
     * By default, SIRIUS initializes with the language set in {@code nls.defaultLanguage} so a switchover
     * to the system language has to be performed manually.
     *
     * @return the language code of the underlying operating system
     */
    @Nullable
    public static String getSystemLanguage() {
        return Locale.getDefault().getLanguage().toLowerCase();
    }

    /**
     * Initializes the engine based on the given classpath
     *
     * @param classpath the classpath used to discover all .properties files
     */
    public static void init(Classpath classpath) {
        blubb.init(classpath);
    }

    /**
     * Start the monitoring of resources in development environments.
     *
     * @param classpath the classpath used to resolve .properties files
     */
    public static void startMonitoring(Classpath classpath) {
        Timers timer = Injector.context().getPart(Timers.class);
        for (String name : blubb.getLoadedResourceBundles()) {
            URL resource = classpath.getLoader().getResource(name);
            if ("file".equals(resource.getProtocol()) && !resource.getFile().contains("!")) {
                timer.addWatchedResource(resource, () -> blubb.reloadBundle(name));
            }
        }
    }

    /**
     * Provides direct access to the translation engine to supply new properties or inspect current ones.
     *
     * @return the internally used translation engine
     */
    public static Babelfish getTranslationEngine() {
        return blubb;
    }

    /**
     * Returns a translated text for the given <tt>property</tt> and the currently active language.
     * <p>
     * If no translation is found, the translation for the default language is used. If still no translation is
     * found, the property itself is returned.
     *
     * @param property the key for which a translation is requested
     * @return a translated string for the current language (or for the default language if no translation was found)
     * or the property itself if no translation for neither of both languages is available.
     */
    public static String get(@Nonnull String property) {
        return blubb.get(property, null, true).translate(getCurrentLanguage(), getFallbackLanguage());
    }

    /**
     * Returns a translated text for the given property in the given language.
     * <p>
     * The same fallback rules as for {@link #get(String)} apply.
     *
     * @param property the key for which a translation is requested
     * @param language a two-letter language code for which the translation is requested
     * @return a translated string in the requested language or a fallback value if no translation was found
     */
    @SuppressWarnings("squid:S2637")
    @Explain("Strings.isEmpty checks for null on language")
    public static String get(@Nonnull String property, @Nullable String language) {
        return blubb.get(property, null, true)
                    .translate(Strings.isEmpty(language) ? getCurrentLanguage() : language, getFallbackLanguage());
    }

    /**
     * Returns one of two or three versions of a translation based on the given numeric for the current language.
     *
     * @param property the property to fetch
     * @param numeric  the numeric used to determine which version to use
     * @return the version of the given property in the current language based on the given numeric
     * @see #get(String, int, String)
     */
    public static String get(@Nonnull String property, int numeric) {
        return get(property, numeric, null);
    }

    /**
     * Returns one of two or three versions of a translation based on the given numeric.
     * <p>
     * The property has to be defined like:
     * <pre>
     * <tt>property.key=Version for 0|Version for 1|Version for many</tt>
     * </pre>
     * <p>
     * Alternatively, only two versions can be given:
     * <pre>
     * <tt>property.key=Version for 1|Version for 0 or many</tt>
     * </pre>
     * <p>
     * Based on the given <tt>numeric</tt> the right version will be chosen.
     * <p>
     * <b>Note:</b> the number will be plainly formatted using {@link String#valueOf(int)}. Use the companion method
     * {@link #get(String, int, Function, String)} and supply e.g. {@link Amount#toString(NumberFormat)} or the like
     * to add "thousand separators" or other formatting.
     *
     * @param property the property to fetch
     * @param numeric  the numeric used to determine which version to use
     * @param language the language to translate for
     * @return the version of the given property in the given language based on the given numeric
     */
    public static String get(@Nonnull String property, int numeric, @Nullable String language) {
        return get(property, numeric, String::valueOf, language);
    }

    /**
     * Returns one of two or three versions of a translation based on the given numeric.
     * <p>
     * The property has to be defined like:
     * <pre>
     * <tt>property.key=Version for 0|Version for 1|Version for many</tt>
     * </pre>
     * <p>
     * Alternatively, only two versions can be given:
     * <pre>
     * <tt>property.key=Version for 1|Version for 0 or many</tt>
     * </pre>
     * <p>
     * Based on the given <tt>numeric</tt> the right version will be chosen.
     *
     * @param property  the property to fetch
     * @param numeric   the numeric used to determine which version to use
     * @param formatter the formatter used to format the numeric
     * @param language  the language to translate for
     * @return the version of the given property in the given language based on the given numeric
     */
    public static String get(@Nonnull String property,
                             int numeric,
                             Function<Integer, String> formatter,
                             @Nullable String language) {
        String value = get(property, language);
        String[] versions = value.split("\\|");

        if (versions.length == 1) {
            Babelfish.LOG.WARN(
                    "A numeric translation was accessed which doesn't provide any versions: %s, Lang: %s, Value: %s\n%s",
                    property,
                    language,
                    value,
                    ExecutionPoint.snapshot());

            return value;
        }

        boolean providesZeroVersion = versions.length == 3;
        return switch (numeric) {
            case 0 -> providesZeroVersion ? versions[0].trim() : formatCount(versions[1], formatter, 0);
            case 1 -> providesZeroVersion ? versions[1].trim() : versions[0].trim();
            default -> formatCount(versions[providesZeroVersion ? 2 : 1], formatter, numeric);
        };
    }

    /**
     * Fills the <tt>${count}</tt> placeholder of the given translation version with the formatted numeric.
     *
     * @param version   the version of a numeric translation, as selected by the caller
     * @param formatter the formatter used to format the numeric
     * @param numeric   the numeric to insert as count
     * @return the translation with the count filled in
     */
    @SuppressWarnings("java:S4276")
    @Explain("The formatter is handed in as Function<Integer, String> by the public get method, so an IntFunction "
             + "would need either an adapter at each call or a public API change.")
    private static String formatCount(String version, Function<Integer, String> formatter, int numeric) {
        return Formatter.create(version.trim()).set("count", formatter.apply(numeric)).format();
    }

    /**
     * Returns a translated text for the given <tt>property</tt> in the given language, falling back to the default
     * language, or an empty optional if no translation was found.
     * <p>
     * The same fallback rules as for {@link #get(String, String)} apply.
     *
     * @param property the key for which a translation is requested
     * @param language a two-letter language code for which the translation is requested
     * @return a translated text in the requested language (or in the default language if no translation for the given
     * language was found). Returns an empty optional if no translation for this property exists at all.
     */
    @SuppressWarnings("squid:S2637")
    @Explain("Strings.isEmpty checks for null on language")
    public static Optional<String> getIfExists(String property, @Nullable String language) {
        if (Strings.isEmpty(property)) {
            return Optional.empty();
        }

        Translation translation = blubb.get(property, null, false);
        if (translation == null) {
            return Optional.empty();
        }

        String targetLanguage = Strings.isEmpty(language) ? getCurrentLanguage() : language;
        if (translation.hasTranslation(targetLanguage)) {
            return Optional.of(translation.translateWithoutFallback(targetLanguage));
        }

        String fallbackLanguage = getFallbackLanguage();
        if (translation.hasTranslation(fallbackLanguage)) {
            return Optional.of(translation.translateWithoutFallback(fallbackLanguage));
        }

        return Optional.empty();
    }

    /**
     * Checks if a translation is available for the given property and language.
     *
     * @param property the property key to check
     * @param language the language to check for or <tt>null</tt> to use the current language
     * @return <tt>true</tt> if a translation is present, <tt>false</tt> otherwise
     */
    @SuppressWarnings("squid:S2637")
    @Explain("Strings.isEmpty checks for null on language")
    public static boolean exists(String property, @Nullable String language) {
        if (Strings.isEmpty(property)) {
            return false;
        }
        Translation translation = blubb.get(property, null, false);
        if (translation == null) {
            return false;
        }

        return Strings.isFilled(translation.translate(Strings.isEmpty(language) ? getCurrentLanguage() : language,
                                                      getFallbackLanguage()));
    }

    /**
     * Returns a translated text for the given <tt>property</tt> or for the given <tt>fallback</tt>, if no translation
     * for <tt>property</tt> was found.
     *
     * @param property the primary key for which a translation is requested
     * @param fallback the fallback key for which a translation is requested
     * @param language a two-letter language code for which the translation is requested
     * @return a translated text in the requested language for the given property, or for the given fallback. If either
     * of both doesn't provide a translation for the given language, the translation for the default
     * language is returned. If neither of both keys exist <tt>property</tt> will be returned.
     */
    @SuppressWarnings("squid:S2637")
    @Explain("Strings.isEmpty checks for null on language")
    public static String safeGet(@Nonnull String property, @Nonnull String fallback, @Nullable String language) {
        return blubb.get(property, fallback, true)
                    .translate(Strings.isEmpty(language) ? getCurrentLanguage() : language, getFallbackLanguage());
    }

    /**
     * Returns a translated text for the given <tt>property</tt> or for the given <tt>fallback</tt>, if no translation
     * for <tt>property</tt> was found.
     *
     * @param property the primary key for which a translation is requested
     * @param fallback the fallback key for which a translation is requested
     * @return a translated text in the current language for the given property, or for the given fallback. If either
     * of both doesn't provide a translation for the given language, the translation for the default
     * language is returned. If neither of both keys exist <tt>property</tt> will be returned.
     */
    public static String safeGet(@Nonnull String property, @Nonnull String fallback) {
        return blubb.get(property, fallback, true).translate(getCurrentLanguage(), getFallbackLanguage());
    }

    /**
     * Translates the given string if it starts with a $ sign.
     *
     * @param keyOrString the string to translate if it starts with a $ sign
     * @return the translated string or the original string if it doesn't start with a $ sign or if no matching
     * translation was found
     */
    public static String smartGet(String keyOrString) {
        return smartGet(keyOrString, null);
    }

    /**
     * Translates the given string if it starts with a $ sign.
     *
     * @param keyOrString the string to translate if it starts with a $ sign
     * @param language    a two-letter language code for which the translation is requested
     * @return the translated string or the original string if it doesn't start with a $ sign or if no matching
     * translation was found
     */
    @SuppressWarnings("squid:S2583")
    @Explain("Duplicate null check as predicate is not enforced by the compiler")
    public static String smartGet(String keyOrString, @Nullable String language) {
        if (keyOrString == null) {
            return keyOrString;
        }

        if (keyOrString.length() > 2 && keyOrString.charAt(0) == '$' && keyOrString.charAt(1) != '{') {
            return NLS.getIfExists(keyOrString.substring(1), language).orElseGet(() -> keyOrString.substring(1));
        }

        return keyOrString;
    }

    /**
     * Creates a formatter using the pattern supplied by the translation value for the given <tt>property</tt>.
     *
     * @param property the property to use for retrieving a translated pattern
     * @return a <tt>Formatter</tt> initialized with the translated text of the given property
     */
    public static Formatter fmtr(@Nonnull String property) {
        return Formatter.create(get(property), getCurrentLanguage());
    }

    /**
     * Creates a formatter using the pattern supplied by the translation value for the given <tt>property</tt>.
     *
     * @param property the property to use for retrieving a translated pattern
     * @param language a two-letter language code for which the translation is requested
     * @return a <tt>Formatter</tt> initialized with the translated text of the given property
     */
    public static Formatter fmtr(@Nonnull String property, @Nullable String language) {
        return Formatter.create(get(property, language), getCurrentLanguage());
    }

    /**
     * Marks a string as deliberately not translated.
     * <p>
     * Can be used to signal that a string needs no internationalization as it is only used on rare cases etc.
     *
     * @param text the text which will be used as output
     * @return the given value for text
     */
    public static String nonNLS(String text) {
        return text;
    }

    /**
     * Provides access to commonly used keys.
     */
    public enum CommonKeys {

        YES, NO, OK, CANCEL, NAME, EDIT, DELETE, SEARCH, SEARCHKEY, REFRESH, CLOSE, DESCRIPTION, SAVE, NEW, BACK,
        FILTER, MONDAY, TUESDAY, WEDNESDAY, THURSDAY, FRIDAY, SATURDAY, SUNDAY, JANUARY, FEBRUARY, MARCH, APRIL, MAY,
        JUNE, JULY, AUGUST, SEPTEMBER, OCTOBER, NOVEMBER, DECEMBER;

        /**
         * Returns the fully qualified key to retrieve the translation
         *
         * @return the fully qualified key which can be supplied to <tt>NLS.get</tt>
         */
        public String key() {
            return "NLS." + name().toLowerCase();
        }

        /**
         * Returns the translation for this key in the current language.
         *
         * @return the translation for this key
         */
        public String translated() {
            return get(key());
        }
    }

    /**
     * Converts a given integer ({@code Calendar.Monday...Calendar.Sunday}) into textual their representation.
     *
     * @param day the weekday to be translated. Use constants {@link Calendar#MONDAY} etc.
     * @return the name of the given weekday in the current language
     * or {@code ""} if an invalid index was given
     */
    public static String getDayOfWeek(int day) {
        return switch (day) {
            case Calendar.MONDAY -> CommonKeys.MONDAY.translated();
            case Calendar.TUESDAY -> CommonKeys.TUESDAY.translated();
            case Calendar.WEDNESDAY -> CommonKeys.WEDNESDAY.translated();
            case Calendar.THURSDAY -> CommonKeys.THURSDAY.translated();
            case Calendar.FRIDAY -> CommonKeys.FRIDAY.translated();
            case Calendar.SATURDAY -> CommonKeys.SATURDAY.translated();
            case Calendar.SUNDAY -> CommonKeys.SUNDAY.translated();
            default -> "";
        };
    }

    /**
     * Returns a two letter abbreviation of the name of the given day, like {@code "Mo"}.
     *
     * @param day the weekday to be translated. Use constants {@link Calendar#MONDAY} etc.
     * @return returns the first two letters of the name
     * or {@code ""} if the given index was invalid.
     */
    public static String getDayOfWeekShort(int day) {
        return Value.of(getDayOfWeek(day)).substring(0, 2);
    }

    /**
     * Returns the name of the given month in the current language
     *
     * @param month the month which name is requested (1..12)
     * @return the name of the given month translated in the current language
     * or <tt>""</tt> if an invalid index was given
     */
    public static String getMonthName(int month) {
        return switch (month) {
            case 1 -> CommonKeys.JANUARY.translated();
            case 2 -> CommonKeys.FEBRUARY.translated();
            case 3 -> CommonKeys.MARCH.translated();
            case 4 -> CommonKeys.APRIL.translated();
            case 5 -> CommonKeys.MAY.translated();
            case 6 -> CommonKeys.JUNE.translated();
            case 7 -> CommonKeys.JULY.translated();
            case 8 -> CommonKeys.AUGUST.translated();
            case 9 -> CommonKeys.SEPTEMBER.translated();
            case 10 -> CommonKeys.OCTOBER.translated();
            case 11 -> CommonKeys.NOVEMBER.translated();
            case 12 -> CommonKeys.DECEMBER.translated();
            default -> "";
        };
    }

    /**
     * Returns a three letter abbreviation of the name of the given month, like <tt>"Jan"</tt>.
     *
     * @param month the month to be translated (January is 1, December is 12).
     * @return returns the first three letters of the name
     * or <tt>""</tt> if the given index was invalid.
     */
    public static String getMonthNameShort(int month) {
        return getMonthNameShort(month, "");
    }

    /**
     * Returns a three letter abbreviation of the name of the given month, like <tt>"Jan"</tt>.
     * If the name is short and has at most 4 characters, the name of the given month is returned instead.
     * The given symbol is only appended if the month was abbreviated so for example you get <tt>"Jan."</tt>
     * but with <tt>"May"</tt> the symbol String is not appended.
     *
     * @param month  the month to be translated (January is 1, December is 12).
     * @param symbol the symbol to append in case of abbreviation
     * @return returns the first three letters of the name, the name of the month if short enough
     * or <tt>""</tt> if the given index was invalid.
     */
    public static String getMonthNameShort(int month, String symbol) {
        String result = getMonthName(month);
        if (result.length() > 4) {
            result = result.substring(0, 3) + symbol;
        }
        return result;
    }

    /**
     * Returns the date format for the given language.
     *
     * @param language the language for which the format is requested
     * @return a format initialized with the pattern described by the given language
     */
    public static DateTimeFormatter getDateFormat(String language) {
        return safeGetDateTimeFormat(language, dateFormatters, "NLS.patternDate");
    }

    /**
     * Returns the short date format (two digit year like 24.10.14) for the given language.
     *
     * @param language the language for which the format is requested
     * @return a format initialized with the pattern described by the given language
     */
    public static DateTimeFormatter getShortDateFormat(String language) {
        return safeGetDateTimeFormat(language, shortDateFormatters, "NLS.patternShortDate");
    }

    /**
     * Returns the full time format (with seconds) for the given language.
     * <p>
     * This should be used to format dates (times). Use {@link #getTimeParseFormat(String)} to parse strings
     * as it is more reluctant (or use {@link #parseUserString(Class, String)}).
     * <p>
     * The pattern in this case will conform to the PHP 5 patterns as these are used by some JavaScript
     * libraries like jQuery timepicker. (See <a href="https://php.net/manual/en/function.date.php">PHP Manual - Date</a>).
     *
     * @param language the language for which the format is requested
     * @return a format initialized with the pattern described by the given language
     */
    public static DateTimeFormatter getTimeFormatWithSeconds(String language) {
        return safeGetDateTimeFormat(language, fullTimeFormatters, "NLS.patternFullTime");
    }

    /**
     * Returns the time format (without seconds) for the given language.
     * <p>
     * This should be used to format dates (times). Use {@link #getTimeParseFormat(String)} to parse strings
     * as it is more reluctant (or use {@link #parseUserString(Class, String)}).
     * </p>
     *
     * @param language the language for which the format is requested
     * @return a format initialized with the pattern described by the given language
     */
    public static DateTimeFormatter getTimeFormat(String language) {
        return safeGetDateTimeFormat(language, timeFormatters, "NLS.patternTime");
    }

    /**
     * Returns the time format which is intended to parse time value in the given language.
     * <p>
     * In contrast to {@link #getTimeFormat(String)} and {@link #getTimeFormatWithSeconds(String)}
     * this is used to parse dates and is more reluctant when it comes to formatting (parses '9:00' whereas
     * <tt>getTimeFormat(String)</tt> only accepts '09:00').
     * </p>
     *
     * @param language the language for which the format is requested
     * @return a format initialized with the pattern described by the given language
     */
    public static DateTimeFormatter getTimeParseFormat(String language) {
        return safeGetDateTimeFormat(language, parseTimeFormatters, "NLS.patternParseTime");
    }

    /**
     * Returns the date and time format (with seconds) for the given language.
     *
     * @param language the language for which the format is requested
     * @return a format initialized with the pattern described by the given language
     */
    public static DateTimeFormatter getDateTimeFormat(String language) {
        return safeGetDateTimeFormat(language, fullDateTimeFormatters, "NLS.patternDateTime");
    }

    /**
     * Returns the date and time format (without seconds) for the given language.
     *
     * @param language the language for which the format is requested
     * @return a format initialized with the pattern described by the given language
     */
    public static DateTimeFormatter getDateTimeFormatWithoutSeconds(String language) {
        return safeGetDateTimeFormat(language, dateTimeFormatters, "NLS.patternDateTime.withoutSeconds");
    }

    private static DateTimeFormatter safeGetDateTimeFormat(String language,
                                                           Map<String, DateTimeFormatter> formatters,
                                                           String nlsProperty) {
        String givenOrCurrentLanguage = Strings.isEmpty(language) ? getCurrentLanguage() : language;
        return formatters.computeIfAbsent(givenOrCurrentLanguage,
                                          effectiveLanguage -> DateTimeFormatter.ofPattern(get(nlsProperty,
                                                                                               effectiveLanguage),
                                                                                           Locale.forLanguageTag(
                                                                                                   effectiveLanguage)));
    }

    /**
     * Returns the format for the current language to format decimal numbers
     *
     * @return a format initialized with the pattern described by the current language
     */
    public static java.text.NumberFormat getDecimalFormat() {
        return getDecimalFormat(getCurrentLanguage());
    }

    /**
     * Returns the format for the given language to format decimal numbers
     *
     * @param language the language for which the format is requested
     * @return a format initialized with the pattern described by the given language
     */
    public static java.text.NumberFormat getDecimalFormat(String language) {
        return new DecimalFormat(get("NLS.patternDecimal", language), getDecimalFormatSymbols(language));
    }

    /**
     * Returns the decimal format symbols for the current language
     *
     * @return the decimal format symbols like thousands separator or decimal separator
     * as described by the current language
     */
    public static DecimalFormatSymbols getDecimalFormatSymbols() {
        return getDecimalFormatSymbols(getCurrentLanguage());
    }

    /**
     * Returns the decimal format symbols for the given language
     *
     * @param language the two-letter code of the language for which the decimal format symbols should be returned
     * @return the decimal format symbols like thousands separator or decimal separator
     * as described by the given language
     */
    public static DecimalFormatSymbols getDecimalFormatSymbols(String language) {
        DecimalFormatSymbols sym = new DecimalFormatSymbols();
        sym.setGroupingSeparator(get("NLS.groupingSeparator", language).charAt(0));
        sym.setDecimalSeparator(get("NLS.decimalSeparator", language).charAt(0));
        return sym;
    }

    /**
     * Creates a new decimal format symbols instance which is independent of the current language or locale and
     * constantly set to use '.' as decimal separator with no grouping separator.
     * <p>
     * This is commonly used to exchange numbers between machines.
     *
     * @return a decimal format symbols instance used for formatting numbers as "machine" strings
     */
    public static DecimalFormatSymbols getMachineFormatSymbols() {
        DecimalFormatSymbols symbols = new DecimalFormatSymbols();
        symbols.setDecimalSeparator('.');
        return symbols;
    }

    /**
     * Formats the given data in a language independent format.
     *
     * @param data the input data which should be converted to string
     * @return string representation of the given object, which can be parsed by
     * {@link #parseMachineString(Class, String)} independently of the language settings
     */
    @SuppressWarnings({"squid:MethodCyclomaticComplexity", "squid:S3776"})
    @Explain("The high complexity as acceptable as it is basically just a list of if statements")
    public static String toMachineString(Object data) {
        if (data == null) {
            return "";
        }
        if (data instanceof String string) {
            return string.trim();
        }
        if (data instanceof Boolean) {
            return data.toString();
        }
        if (data instanceof Temporal temporal) {
            // Convert Instant to LocalDateTime to permit a "normal" time format
            if (data instanceof Instant instant) {
                temporal = LocalDateTime.ofInstant(instant, ZoneId.systemDefault());
            }
            if (ChronoUnit.HOURS.isSupportedBy(temporal)) {
                if (!ChronoField.DAY_OF_MONTH.isSupportedBy(temporal)) {
                    return MACHINE_FORMAT_TIME_FORMAT.format(temporal);
                } else {
                    return MACHINE_DATE_TIME_FORMAT.format(temporal);
                }
            } else {
                return MACHINE_DATE_FORMAT.format(temporal);
            }
        }
        if (data instanceof Integer) {
            return String.valueOf(data);
        }
        if (data instanceof Long) {
            return String.valueOf(data);
        }
        if (data instanceof Amount amount) {
            return amount.toMachineString();
        }
        if (data instanceof BigDecimal bigDecimal) {
            return bigDecimal.toPlainString();
        }
        if (data instanceof Double) {
            return String.valueOf(data);
        }
        if (data.getClass().isEnum()) {
            return ((Enum<?>) data).name();
        }
        if (data instanceof Float) {
            return String.valueOf(data);
        }
        if (data instanceof Throwable throwable) {
            return writeThreadStrace(throwable);
        }
        return String.valueOf(data);
    }

    private static String writeThreadStrace(Throwable data) {
        StringWriter writer = new StringWriter();
        PrintWriter printer = new PrintWriter(writer);
        data.printStackTrace(printer);
        String result = writer.toString();
        printer.close();
        return result;
    }

    /**
     * Formats the given data according to the format rules of the current language
     *
     * @param object the object to be converted to a string
     * @return a string representation of the given object, formatted by the language settings of the current language
     */
    public static String toUserString(Object object) {
        return toUserString(object, getCurrentLanguage());
    }

    /**
     * Formats the given data according to the format rules of the given language
     *
     * @param data     the object to be converted to a string
     * @param language a two-letter language code for which the translation is requested
     * @return a string representation of the given object, formatted by the language settings of the current language
     */
    @SuppressWarnings("squid:S3776")
    @Explain("The high complexity as acceptable as it is basically just a list of if statements")
    public static String toUserString(Object data, String language) {
        if (data == null) {
            return "";
        }
        if (data instanceof String string) {
            return string.trim();
        }
        if (data instanceof Boolean bool) {
            if (bool.booleanValue()) {
                return NLS.get(CommonKeys.YES.key(), language);
            } else {
                return NLS.get(CommonKeys.NO.key(), language);
            }
        }
        if (data instanceof Temporal temporal) {
            // Convert Instant to LocalDateTime to permit a "normal" time format
            if (data instanceof Instant instant) {
                temporal = LocalDateTime.ofInstant(instant, ZoneId.systemDefault());
            }
            if (ChronoUnit.HOURS.isSupportedBy(temporal)) {
                if (!ChronoField.DAY_OF_MONTH.isSupportedBy(temporal)) {
                    return getTimeFormatWithSeconds(language).format(temporal);
                } else {
                    return getDateTimeFormat(language).format(temporal);
                }
            } else {
                return getDateFormat(language).format(temporal);
            }
        }
        if (data instanceof Integer) {
            return String.valueOf(data);
        }
        if (data instanceof Long) {
            return String.valueOf(data);
        }
        if (data instanceof BigDecimal bigDecimal) {
            return getDecimalFormat(language).format(bigDecimal.doubleValue());
        }
        if (data instanceof Double) {
            return getDecimalFormat(language).format(data);
        }
        if (data instanceof Float) {
            return getDecimalFormat(language).format(data);
        }
        if (data instanceof Throwable throwable) {
            return writeThreadStrace(throwable);
        }
        return String.valueOf(data);
    }

    /**
     * Returns the given value, or a placeholder naming it as missing in the current language if it is empty.
     *
     * @param value the value to show
     * @return the value itself, or the placeholder if it is empty
     * @see #valueOrPlaceholder(String, String)
     */
    public static String valueOrPlaceholder(@Nullable String value) {
        return valueOrPlaceholder(value, getCurrentLanguage());
    }

    /**
     * Returns the given value, or a placeholder naming it as missing in the given language if it is empty.
     * <p>
     * A text containing an empty value otherwise drops it silently, such as an empty entry within an enumeration,
     * which then reads as a stray separator. The placeholder, e.g. <tt>(leer)</tt>, is maintained as
     * <tt>NLS.emptyValue</tt> including its brackets, as how a missing value is marked is a convention of the
     * language rather than of the caller.
     * <p>
     * The value is taken as it is: only <tt>null</tt> and an empty string count as empty, whereas one consisting of
     * whitespace is returned unchanged. A value which is no string yet is to be rendered beforehand, e.g. via
     * {@link #toUserString(Object, String)}, which also trims it.
     *
     * @param value    the value to show
     * @param language a two-letter language code for which the placeholder is requested
     * @return the value itself, or the placeholder if it is empty
     */
    public static String valueOrPlaceholder(@Nullable String value, String language) {
        return Strings.isFilled(value) ? value : get("NLS.emptyValue", language);
    }

    /**
     * Converts dates to a "human" (e.g. "today", "yesterday") format.
     * <p>
     * The following texts are supported:
     * <ul>
     * <li>If the given date contains a time and is less than 30 min ago: "some minutes ago"</li>
     * <li>If the given date contains a time and is less than 60 min ago: "N minutes ago"</li>
     * <li>If the given date contains a time and is less than 2 hours ago: "one hour ago"</li>
     * <li>If the given date contains a time and is less than 6 hours ago: "N hours ago"</li>
     * <li>If the given date is today: "today"</li>
     * <li>If the given date is tomorrow: "tomorrow"</li>
     * <li>If the given date is yesterday: "yesterday"</li>
     * <li>For everything else we use the date format (note that in this case the time is omitted</li>
     * </ul>
     *
     * @param date the date to be formatted
     * @return a date string which a human would use in common sentences
     */
    public static String toSpokenDate(Temporal date) {
        if (date == null) {
            return "";
        }

        ZonedDateTime now = now();
        if (ChronoUnit.HOURS.isSupportedBy(date)) {
            return formatSpokenDateWithTime(date, now);
        } else {
            return formatSpokenDate(date, now.toLocalDate());
        }
    }

    /**
     * Determines the current date and time which {@link #toSpokenDate(Temporal)} compares against.
     * <p>
     * Uses the {@link TimeProvider} so that tests can supply a fixed clock. As this class may be used before the
     * framework has injected all parts, it falls back to the system clock in this case. Unless a test configures
     * otherwise, both use the system default time zone (for the provider: as it was when its clock was created).
     * <p>
     * The result carries the zone of the clock, so that given local date times can be interpreted in it.
     *
     * @return the current date and time in the zone of the clock
     */
    private static ZonedDateTime now() {
        if (timeProvider != null) {
            return ZonedDateTime.now(timeProvider.getClock());
        }
        return ZonedDateTime.now(Clock.systemDefaultZone());
    }

    private static String formatSpokenDate(Temporal date, LocalDate today) {
        // Check if we have a date which is not "today"....
        LocalDate givenDate = LocalDate.from(date);
        LocalDate tomorrow = today.plusDays(1);
        if (tomorrow.equals(givenDate)) {
            // Handle tomorrow
            return NLS.get("NLS.tomorrow");
        }

        LocalDate yesterday = today.minusDays(1);
        if (yesterday.equals(givenDate)) {
            // Handle yesterday
            return NLS.get("NLS.yesterday");
        }

        if (tomorrow.isBefore(givenDate) || yesterday.isAfter(givenDate)) {
            // Handle dates in the future or the past
            return getDateFormat(getCurrentLanguage()).format(givenDate);
        } else {
            return NLS.get("NLS.today");
        }
    }

    private static String formatSpokenDateWithTime(Temporal date, ZonedDateTime now) {
        // We have a time, perform some nice formatting. The given wall-clock time is interpreted in the zone of the
        // clock, so that all intervals below are measured in real time, even across a daylight saving time change.
        // When the clocks are turned back, a wall-clock time occurs twice: we then prefer the current offset, as
        // the given time most likely lies close to now...
        ZonedDateTime givenDateTime = ZonedDateTime.ofLocal(LocalDateTime.from(date), now.getZone(), now.getOffset());
        if (givenDateTime.isAfter(now)) {
            return formatSpokenFutureDateWithTime(date, givenDateTime, now);
        }
        if (givenDateTime.isAfter(now.minusHours(12))) {
            return formatSpokenRecentDateWithTime(givenDateTime, now);
        }

        if (!ChronoField.DAY_OF_MONTH.isSupportedBy(date)) {
            // We don't have a date and the time difference is quite big -> simply format the time...
            return getTimeFormat(getCurrentLanguage()).format(date);
        }

        return formatSpokenDate(date, now.toLocalDate());
    }

    private static String formatSpokenFutureDateWithTime(Temporal date,
                                                         ZonedDateTime givenDateTime,
                                                         ZonedDateTime now) {
        if (givenDateTime.isBefore(now.plusHours(1))) {
            return NLS.get("NLS.nextHour");
        }
        if (givenDateTime.isBefore(now.plusHours(4))) {
            return NLS.fmtr("NLS.inNHours").set("hours", Duration.between(now, givenDateTime).toHours()).format();
        }
        if (ChronoField.DAY_OF_MONTH.isSupportedBy(date) && !now.toLocalDate().equals(LocalDate.from(date))) {
            return formatSpokenDate(date, now.toLocalDate());
        }

        return getTimeFormat(getCurrentLanguage()).format(date);
    }

    private static String formatSpokenRecentDateWithTime(ZonedDateTime givenDateTime, ZonedDateTime now) {
        if (givenDateTime.isAfter(now.minusMinutes(30))) {
            return NLS.get("NLS.someMinutesAgo");
        }
        if (givenDateTime.isAfter(now.minusMinutes(59))) {
            return NLS.fmtr("NLS.nMinutesAgo")
                      .set("minutes", Duration.between(givenDateTime, now).toMinutes())
                      .format();
        }
        if (givenDateTime.isAfter(now.minusHours(2))) {
            return NLS.get("NLS.oneHourAgo");
        }
        return NLS.fmtr("NLS.nHoursAgo").set("hours", Duration.between(givenDateTime, now).toHours()).format();
    }

    /**
     * Parses the given string by expecting a machine independent format.
     * <p>
     * This can parse all strings generated by <tt>toMachineString</tt>
     *
     * @param clazz the expected class of the value to be parsed
     * @param value the string to be parsed
     * @param <V>   the target type to be parsed
     * @return an instance of <tt>clazz</tt> representing the parsed string or <tt>null</tt> if value was empty.
     * @throws IllegalArgumentException if the given input was not well-formed or if instances of <tt>clazz</tt>
     *                                  cannot be created. The thrown exception has a translated error message which
     *                                  can be directly presented to the user.
     */
    @SuppressWarnings("unchecked")
    public static <V> V parseMachineString(Class<V> clazz, String value) {
        if (Strings.isEmpty(value)) {
            return null;
        }
        if (String.class.equals(clazz)) {
            return (V) value;
        }
        return parseBasicTypesFromMachineString(clazz, value);
    }

    @SuppressWarnings({"unchecked", "squid:S3776"})
    @Explain("The high complexity as acceptable as it is basically just a list of if statements")
    private static <V> V parseBasicTypesFromMachineString(Class<V> clazz, String value) {
        if (Integer.class.equals(clazz) || int.class.equals(clazz)) {
            try {
                return (V) Integer.valueOf(parseMachineString(BigDecimal.class, value).intValueExact());
            } catch (IllegalArgumentException | ArithmeticException exception) {
                throw new IllegalArgumentException(fmtr("NLS.errInvalidIntegerNumber").set("value", value).format(),
                                                   exception);
            }
        }
        if (Long.class.equals(clazz) || long.class.equals(clazz)) {
            try {
                return (V) Long.valueOf(parseMachineString(BigDecimal.class, value).longValueExact());
            } catch (IllegalArgumentException | ArithmeticException exception) {
                throw new IllegalArgumentException(fmtr("NLS.errInvalidIntegerNumber").set("value", value).format(),
                                                   exception);
            }
        }
        if (Float.class.equals(clazz) || float.class.equals(clazz)) {
            try {
                Double result = Double.valueOf(value);
                return (result == null) ? null : (V) Float.valueOf(result.floatValue());
            } catch (NumberFormatException exception) {
                throw new IllegalArgumentException(fmtr("NLS.errInvalidDecimalNumber").set("value", value).format(),
                                                   exception);
            }
        }
        if (Double.class.equals(clazz) || double.class.equals(clazz)) {
            try {
                return (V) Double.valueOf(value);
            } catch (NumberFormatException exception) {
                throw new IllegalArgumentException(fmtr("NLS.errInvalidDecimalNumber").set("value", value).format(),
                                                   exception);
            }
        }
        if (BigDecimal.class.equals(clazz)) {
            try {
                return (V) new BigDecimal(value);
            } catch (NumberFormatException exception) {
                throw new IllegalArgumentException(fmtr("NLS.errInvalidDecimalNumber").set("value", value).format(),
                                                   exception);
            }
        }
        if (Boolean.class.equals(clazz) || boolean.class.equals(clazz)) {
            return (V) Boolean.valueOf(value);
        }

        return parseDatesFromMachineString(clazz, value);
    }

    @SuppressWarnings("unchecked")
    private static <V> V parseDatesFromMachineString(Class<V> clazz, String value) {
        if (LocalDate.class.equals(clazz)) {
            try {
                return (V) LocalDate.from(MACHINE_DATE_FORMAT.parse(value));
            } catch (DateTimeParseException exception) {
                throw new IllegalArgumentException(fmtr("NLS.errInvalidDate").set("value", value)
                                                                             .set("format", "yyyy-MM-dd")
                                                                             .format(), exception);
            }
        }
        if (LocalDateTime.class.equals(clazz)) {
            try {
                return (V) LocalDateTime.from(MACHINE_DATE_TIME_FORMAT.parse(value));
            } catch (DateTimeParseException exception) {
                throw new IllegalArgumentException(fmtr("NLS.errInvalidDate").set("value", value)
                                                                             .set("format", "yyyy-MM-dd HH:mm:ss")
                                                                             .format(), exception);
            }
        }
        if (ZonedDateTime.class.equals(clazz)) {
            try {
                return (V) LocalDateTime.from(MACHINE_DATE_TIME_FORMAT.parse(value)).atZone(ZoneId.systemDefault());
            } catch (DateTimeParseException exception) {
                throw new IllegalArgumentException(fmtr("NLS.errInvalidDate").set("value", value)
                                                                             .set("format", "yyyy-MM-dd HH:mm:ss")
                                                                             .format(), exception);
            }
        }
        if (LocalTime.class.equals(clazz)) {
            try {
                return (V) LocalTime.from(MACHINE_PARSE_TIME_FORMAT.parse(value));
            } catch (DateTimeParseException exception) {
                throw new IllegalArgumentException(fmtr("NLS.errInvalidDate").set("value", value)
                                                                             .set("format", "H:mm[:ss]")
                                                                             .format(), exception);
            }
        }

        throw new IllegalArgumentException(fmtr("NLS.parseError").set("type", clazz).format());
    }

    /**
     * Parses the given string by expecting a format as defined by the given language.
     *
     * @param clazz    the expected class of the value to be parsed
     * @param value    the string to be parsed
     * @param language the two-letter code of the language which format should be used
     * @param <V>      the target type to be parsed
     * @return an instance of <tt>clazz</tt> representing the parsed string or <tt>null</tt> if value was empty.
     * @throws IllegalArgumentException if the given input was not well-formed or if instances of <tt>clazz</tt>
     *                                  cannot be created. The thrown exception has a translated error message which
     *                                  can be directly presented to the user.
     */
    @SuppressWarnings("unchecked")
    public static <V> V parseUserString(Class<V> clazz, String value, String language) {
        if (Strings.isEmpty(value)) {
            return null;
        }
        if (String.class.equals(clazz)) {
            return (V) value;
        }
        return parseBasicTypesFromUserString(clazz, value, language);
    }

    @SuppressWarnings({"unchecked", "squid:S3776"})
    @Explain("The high complexity as acceptable as it is basically just a list of if statements")
    private static <V> V parseBasicTypesFromUserString(Class<V> clazz, String value, String language) {
        if (Integer.class.equals(clazz) || int.class.equals(clazz)) {
            try {
                return (V) Integer.valueOf(parseDecimalNumberFromUser(value, language).intValueExact());
            } catch (NumberFormatException | ArithmeticException exception) {
                throw new IllegalArgumentException(fmtr("NLS.errInvalidIntegerNumber").set("value", value).format(),
                                                   exception);
            }
        }
        if (Long.class.equals(clazz) || long.class.equals(clazz)) {
            try {
                return (V) Long.valueOf(parseDecimalNumberFromUser(value, language).longValueExact());
            } catch (NumberFormatException | ArithmeticException exception) {
                throw new IllegalArgumentException(fmtr("NLS.errInvalidIntegerNumber").set("value", value).format(),
                                                   exception);
            }
        }
        if (Float.class.equals(clazz) || float.class.equals(clazz)) {
            return (V) Float.valueOf(parseDecimalNumberFromUser(value, language).floatValue());
        }
        if (Double.class.equals(clazz) || double.class.equals(clazz)) {
            return (V) Double.valueOf(parseDecimalNumberFromUser(value, language).doubleValue());
        }
        if (Amount.class.equals(clazz)) {
            return (V) Amount.of(parseDecimalNumberFromUser(value, language));
        }
        if (BigDecimal.class.equals(clazz)) {
            return (V) parseDecimalNumberFromUser(value, language);
        }
        if (Boolean.class.equals(clazz) || boolean.class.equals(clazz)) {
            if (NLS.get(CommonKeys.YES.key(), language).equalsIgnoreCase(value)) {
                return (V) Boolean.TRUE;
            }
            if (NLS.get(CommonKeys.NO.key(), language).equalsIgnoreCase(value)) {
                return (V) Boolean.FALSE;
            }
            return (V) Boolean.valueOf(Boolean.parseBoolean(value));
        }
        return parseDatesFromUserString(clazz, value, language);
    }

    private static BigDecimal parseDecimalNumberFromUser(String value, String language) {
        try {
            Double result = tryParseMachineFormat(value);
            if (result != null) {
                return BigDecimal.valueOf(result);
            }

            return parseLocalizedDecimal(value, language);
        } catch (NumberFormatException exception) {
            throw new IllegalArgumentException(fmtr("NLS.errInvalidDecimalNumber").set("value", value).format(),
                                               exception);
        }
    }

    /**
     * Parses the given value using the decimal format of the given language.
     * <p>
     * If the localized format cannot parse the value, it is handed to {@link Double#valueOf(String)} as a last resort.
     *
     * @throws NumberFormatException if neither attempt can parse the value
     */
    private static BigDecimal parseLocalizedDecimal(String value, String language) {
        try {
            return BigDecimal.valueOf(getDecimalFormat(language).parse(value).doubleValue());
        } catch (ParseException exception) {
            Exceptions.ignore(exception);
            return BigDecimal.valueOf(Double.valueOf(value));
        }
    }

    /**
     * If there is exactly one "." in the pattern and no "," and we have less than 3 digits behind the "." we treat this
     * as english decimal format and not as german grouping separator.
     *
     * @param value the parsed value or <tt>null</tt> if the format doesn't match
     * @return <tt>true</tt> if the format being used is an english / technical one and not a german one where "." is the
     * thousand separator
     */
    private static Double tryParseMachineFormat(String value) {
        if (!".".equals(NLS.get("NLS.groupingSeparator"))) {
            return null;
        }
        if (!value.contains(".") || value.contains(",")) {
            return null;
        }
        if (value.indexOf('.') == value.lastIndexOf('.') && value.indexOf('.') > value.length() - 4) {
            try {
                return Double.valueOf(value);
            } catch (Exception exception) {
                Exceptions.ignore(exception);
            }
        }
        return null;
    }

    @SuppressWarnings("unchecked")
    private static <V> V parseDatesFromUserString(Class<V> clazz, String value, String language) {
        boolean invertMonthAndDay = "fr".equals(language);
        if (LocalDate.class.equals(clazz)) {
            try {
                AdvancedDateParser parser = new AdvancedDateParser(language, invertMonthAndDay);
                return (V) parser.parse(value).asDateTime().toLocalDate();
            } catch (ParseException exception) {
                throw new IllegalArgumentException(exception.getMessage(), exception);
            }
        }
        if (LocalDateTime.class.equals(clazz)) {
            try {
                AdvancedDateParser parser = new AdvancedDateParser(language, invertMonthAndDay);
                return (V) parser.parse(value).asDateTime();
            } catch (ParseException exception) {
                throw new IllegalArgumentException(exception.getMessage(), exception);
            }
        }
        if (ZonedDateTime.class.equals(clazz)) {
            try {
                AdvancedDateParser parser = new AdvancedDateParser(language, invertMonthAndDay);
                return (V) parser.parse(value).asDateTime().atZone(ZoneId.systemDefault());
            } catch (ParseException exception) {
                throw new IllegalArgumentException(exception.getMessage(), exception);
            }
        }
        if (LocalTime.class.equals(clazz)) {
            try {
                return (V) LocalTime.from(NLS.getTimeParseFormat(language).parse(value.toUpperCase()));
            } catch (DateTimeParseException exception) {
                throw new IllegalArgumentException(fmtr("NLS.errInvalidTime").set("value", value).format(), exception);
            }
        }
        if (AdvancedDateParser.DateSelection.class.equals(clazz)) {
            try {
                AdvancedDateParser parser = new AdvancedDateParser(language, invertMonthAndDay);
                return (V) parser.parse(value);
            } catch (ParseException exception) {
                throw new IllegalArgumentException(exception.getMessage(), exception);
            }
        }

        throw new IllegalArgumentException(fmtr("NLS.parseError").set("type", clazz).format());
    }

    /**
     * Parses the given string by expecting a format as defined by the current language.
     *
     * @param clazz  the expected class of the value to be parsed
     * @param string the string to be parsed
     * @param <V>    the target type to be parsed
     * @return an instance of <tt>clazz</tt> representing the parsed string or <tt>null</tt> if value was empty.
     * @throws IllegalArgumentException if the given input was not well-formed or if instances of <tt>clazz</tt>
     *                                  cannot be created. The thrown exception has a translated error message which
     *                                  can be directly presented to the user.
     */
    public static <V> V parseUserString(Class<V> clazz, String string) {
        return parseUserString(clazz, string, getCurrentLanguage());
    }

    /**
     * Converts a given time range to a human-readable format using the current language
     *
     * @param duration       the duration
     * @param includeSeconds determines whether to include seconds or to ignore everything below minutes
     * @param includeMillis  determines whether to include milliseconds or to ignore everything below seconds
     * @return a string representation of the given duration in days, hours, minutes and,
     * if enabled, seconds and milliseconds
     */
    public static String convertDuration(Duration duration, boolean includeSeconds, boolean includeMillis) {
        if (duration == null) {
            return "";
        }

        StringBuilder result = new StringBuilder();

        long days = duration.toDaysPart();
        if (days > 0) {
            appendDurationValue(result, "NLS.days", days);
        }
        int hours = duration.toHoursPart();
        if (hours > 0) {
            appendDurationValue(result, "NLS.hours", hours);
        }
        int minutes = duration.toMinutesPart();
        if (minutes > 0) {
            appendDurationValue(result, "NLS.minutes", minutes);
        }
        if (includeSeconds) {
            int seconds = duration.toSecondsPart();
            if (seconds > 0) {
                appendDurationValue(result, "NLS.seconds", seconds);
            }
            int millis = duration.toMillisPart();
            if (includeMillis && millis > 0) {
                appendDurationValue(result, "NLS.milliseconds", millis);
            }
        }

        return result.toString();
    }

    /**
     * Converts the given duration to a human-readable format including seconds and milliseconds using the current language
     * <p>
     * This is a boilerplate method for {@link #convertDuration(Duration, boolean, boolean)} with
     * <tt>includeSeconds</tt> and <tt>includeMillis</tt> set to <tt>true</tt>.
     *
     * @param duration the duration
     * @return a string representation of the given duration in days, hours, minutes, seconds and milliseconds
     */
    public static String convertDuration(Duration duration) {
        return convertDuration(duration, true, true);
    }

    private static void appendDurationValue(StringBuilder result, String key, long value) {
        if (!result.isEmpty()) {
            result.append(", ");
        }
        result.append(get(key, (int) value));
    }

    /**
     * Converts the given time range to a time representation format typically found in digital clocks (like 12:05:17).
     *
     * @param duration the duration
     * @return a string representation of the given duration as seen in digital clocks
     */
    public static String convertDurationToDigitalClockFormat(Duration duration) {
        return Strings.apply("%02d:%02d:%02d", duration.toHours(), duration.toMinutesPart(), duration.toSecondsPart());
    }

    /**
     * Outputs integer numbers without decimals, but fractional numbers with two digits.
     * <p>
     * Discards fractional parts which absolute value is less or equal to {@code 0.00001}.
     *
     * @param number the number to be rounded
     * @return a string representation using the current languages decimal format.
     * Rounds fractional parts less or equal to <tt>0.00001</tt>
     */
    public static String smartRound(double number) {
        if (Math.abs(Math.floor(number) - number) > 0.000001D) {
            return NLS.toUserString(number);
        } else {
            return String.valueOf(Math.round(number));
        }
    }

    /**
     * Converts a file or byte size.
     * <p>
     * This supports sizes up to petabyte. Uses conventional SI-prefixed abbreviations like kB, MB.
     *
     * @param size the size to format in bytes
     * @return an english representation (using dot as decimal separator) along with one of the known abbreviations:
     * <tt>Bytes, KB, MB, GB, TB, PB</tt>.
     */
    public static String formatSize(long size) {
        int index = 0;
        double sizeAsFloat = size;
        while (sizeAsFloat > 1000 && index < UNITS.length - 1) {
            sizeAsFloat = sizeAsFloat / 1000;
            index++;
        }
        return Amount.of(sizeAsFloat).toSmartRoundedString(NumberFormat.MACHINE_TWO_DECIMAL_PLACES)
               + " "
               + UNITS[index];
    }

    /**
     * Quotes the given string using localized primary quotation marks. In English, for instance, a string will be
     * wrapped into “…”.
     *
     * @param value the string to be quoted
     * @return the quoted string
     */
    public static String quote(String value) {
        return NLS.fmtr("NLS.quoted.primary").set("value", value).format();
    }

    /**
     * Quotes the given string using localized primary quotation marks. In English, for instance, a string will be
     * wrapped into “…”.
     *
     * @param value    the string to be quoted
     * @param language a two-letter language code for which quoting is requested
     * @return the quoted string
     */
    public static String quote(String value, String language) {
        return NLS.fmtr("NLS.quoted.primary", language).set("value", value).format();
    }

    /**
     * Quotes the given string using localized secondary quotation marks. In English, for instance, a string will be
     * wrapped into ‘…’.
     *
     * @param value the string to be quoted
     * @return the quoted string
     */
    public static String quoteSecondary(String value) {
        return NLS.fmtr("NLS.quoted.secondary").set("value", value).format();
    }

    /**
     * Quotes the given string using localized secondary quotation marks. In English, for instance, a string will be
     * wrapped into ‘…’.
     *
     * @param value    the string to be quoted
     * @param language a two-letter language code for which quoting is requested
     * @return the quoted string
     */
    public static String quoteSecondary(String value, String language) {
        return NLS.fmtr("NLS.quoted.secondary", language).set("value", value).format();
    }
}

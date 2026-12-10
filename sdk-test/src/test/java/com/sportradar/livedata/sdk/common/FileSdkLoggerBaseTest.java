/***************************************************************
 * Copyright (c) 2013, Sportradar AG                           *
 ***************************************************************/

package com.sportradar.livedata.sdk.common;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.LoggerContext;
import ch.qos.logback.classic.spi.ILoggingEvent;
import com.sportradar.livedata.sdk.common.classes.FileSdkLogger;
import com.sportradar.livedata.sdk.common.classes.RealTimeProvider;
import com.sportradar.livedata.sdk.common.enums.SdkLogAppenderType;
import com.sportradar.livedata.sdk.common.settings.LoggerSettings;
import com.sportradar.livedata.sdk.common.timer.PeriodicTimer;
import com.sportradar.livedata.sdk.common.timer.TimeProvider;
import com.sportradar.livedata.sdk.common.timer.Timer;
import com.sportradar.livedata.sdk.feed.common.entities.EventIdentifier;
import org.apache.commons.lang3.ArrayUtils;
import org.joda.time.DateTime;
import org.joda.time.Duration;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.slf4j.LoggerFactory;
import org.slf4j.Marker;

import java.io.File;
import java.io.FileOutputStream;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Executors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SuppressWarnings("ResultOfMethodCallIgnored")
public class FileSdkLoggerBaseTest {

    private static final String ROOT_NS = FileSdkLogger.ROOT_NS + ".logger";

    private final String tmpLogPath = System.getProperty("java.io.tmpdir") + File.separator + "logs";
    @TempDir
    File directory;
    private File tmpDirectory;
    private LoggerSettings loggerSettings;
    private FileSdkLogger fileSdkLogger;
    private DummyLBAppender listAppender;
    private Logger invalidMessageLogger;
    protected Logger trafficLogger;
    private Logger clientInteractionLogger;
    private Logger alertLogger;

    FileSdkLoggerBaseTest() {
    }

    @BeforeEach
    void setUp() throws Exception {
        File logDirectory = new File(directory, tmpLogPath);
        if (!logDirectory.exists() && !logDirectory.isDirectory()) {
            logDirectory.mkdir();
        }
        Logger logger = (Logger) LoggerFactory.getLogger(ROOT_NS);
        tmpDirectory = Files.createTempDirectory(directory.toPath(), "file_logger_test").toFile();
        String logPath = tmpDirectory.getAbsolutePath();

        Timer timer = new PeriodicTimer(Executors.newScheduledThreadPool(1));
        loggerSettings =
                LoggerSettings.builder()
                        .logPath(logPath)
                        .oldLogCleanupInterval(Duration.standardHours(1))
                        .oldLogMaxAge(Duration.standardMinutes(5))
                        .alertLogLevel(Level.ALL)
                        .clientInteractionLogLevel(Level.INFO)
                        .executionLogLevel(Level.INFO)
                        .invalidMsgLogLevel(Level.INFO)
                        .trafficLogLevel(Level.INFO)
                        .maxFileSize(1024*1024*10)
                        .build();
        String markerName = "markerName";
        fileSdkLogger = new FileSdkLogger(loggerSettings, timer, markerName);

        listAppender = new DummyLBAppender();
        LoggerContext loggerContext = logger.getLoggerContext();
        listAppender.setContext(loggerContext);

        DummyLBAppender rootListAppender = new DummyLBAppender();
        rootListAppender.setContext(loggerContext);

        final String markerNameWithDot = "." + markerName;
        final String markerNameWithDotPlusDot = "." + markerName + ".";

        Logger sdkRootLogger = loggerContext.getLogger(ROOT_NS + ".common");
        assertThat(sdkRootLogger).isInstanceOf(Logger.class);
        Logger sdkRootMarkerLogger = loggerContext.getLogger(ROOT_NS + markerNameWithDot);
        assertThat(sdkRootMarkerLogger).isInstanceOf(Logger.class);
        invalidMessageLogger = getLogger(fileSdkLogger, ROOT_NS + markerNameWithDotPlusDot + SdkLogAppenderType.INVALID_MSG.getFileName());
        trafficLogger = getLogger(fileSdkLogger, ROOT_NS + markerNameWithDotPlusDot + SdkLogAppenderType.TRAFFIC.getFileName());
        clientInteractionLogger = getLogger(fileSdkLogger, ROOT_NS + markerNameWithDotPlusDot + SdkLogAppenderType.CLIENT_INTERACTION.getFileName());
        alertLogger = getLogger(fileSdkLogger, ROOT_NS + markerNameWithDotPlusDot + SdkLogAppenderType.ALERT.getFileName());

        sdkRootLogger.addAppender(rootListAppender);
        sdkRootMarkerLogger.addAppender(rootListAppender);
        invalidMessageLogger.addAppender(listAppender);
        trafficLogger.addAppender(listAppender);
        clientInteractionLogger.addAppender(listAppender);
        alertLogger.addAppender(listAppender);
        listAppender.start();
        rootListAppender.start();
    }

    @AfterEach
    void tearDown() {
        TimeProvider.setCurrent(new RealTimeProvider());
    }

    @SuppressWarnings("unchecked")
    public static Logger getLogger(FileSdkLogger sdkLogger, String loggerName) throws Exception {
        Map<Logger, Marker> markers;
        Logger logger = null;
        Field fieldMarker = sdkLogger.getClass().getDeclaredField("markers");
        fieldMarker.setAccessible(true);
        markers = (Map<Logger, Marker>) fieldMarker.get(sdkLogger);

        if (markers != null) {
            for (Map.Entry<Logger, Marker> entry : markers.entrySet()) {
                if (loggerName.equals(entry.getKey().getName())) {
                    logger = entry.getKey();
                    break;
                }
            }
        }
        return logger;
    }

    @Test
    void testLogTraffic() {
        assertThat(trafficLogger).isInstanceOf(Logger.class);
        boolean result = fileSdkLogger.isLevelEnabled(Level.INFO, SdkLogAppenderType.TRAFFIC);
        assertThat(result).isTrue();

        final String outMessage = "test out traffic";
        final String outMessagePrefix = "-> ";

        fileSdkLogger.logTraffic(true, outMessage);
        List<ILoggingEvent> loggingEvents = listAppender.list;
        assertThat(loggingEvents).hasSize(1);
        ILoggingEvent event = loggingEvents.get(0);
        assertThat(event.getFormattedMessage()).isEqualTo(outMessagePrefix + outMessage);
        assertThat(event.getLevel()).isEqualTo(Level.INFO);

        final String inMessage = "test in traffic";
        final String inMessagePrefix = "<- ";
        fileSdkLogger.logTraffic(false, inMessage);
        assertThat(loggingEvents).hasSize(2);
        event = loggingEvents.get(1);
        assertThat(event.getFormattedMessage()).isEqualTo(inMessagePrefix + inMessage);
        assertThat(event.getLevel()).isEqualTo(Level.INFO);
    }

    @Test
    void testLogClientInteraction() {
        assertThat(clientInteractionLogger).isInstanceOf(Logger.class);
        boolean result = fileSdkLogger.isLevelEnabled(Level.INFO, SdkLogAppenderType.CLIENT_INTERACTION);
        assertThat(result).isTrue();

        final String messagePrefix = "";
        final String message = "test client interaction message 123";
        Level level = Level.INFO;
        fileSdkLogger.logClientInteraction(level, message);

        List<ILoggingEvent> loggingEvents = listAppender.list;
        assertThat(loggingEvents).hasSize(1);
        ILoggingEvent event = loggingEvents.get(0);
        assertThat(event.getFormattedMessage()).isEqualTo(messagePrefix + message);
        assertThat(event.getLevel()).isEqualTo(level);
    }

    @Test
    void testLogAlert() {
        assertThat(alertLogger).isInstanceOf(Logger.class);
        boolean result = fileSdkLogger.isLevelEnabled(Level.INFO, SdkLogAppenderType.ALERT);
        assertThat(result).isTrue();

        final String message = "test 123 alert logger";
        Level level = Level.INFO;
        fileSdkLogger.logAlert(level, message);

        List<ILoggingEvent> loggingEvents = listAppender.list;
        assertThat(loggingEvents).hasSize(1);
        ILoggingEvent event = loggingEvents.get(0);
        assertThat(event.getFormattedMessage()).isEqualTo(message);
        assertThat(event.getLevel()).isEqualTo(level);
    }



    @Test
    void testLogInvalidMessage() {
        assertThat(invalidMessageLogger).isInstanceOf(Logger.class);

        final String message = "test 123 invalid message logger";
        Level level = Level.INFO;
        fileSdkLogger.logInvalidMessage(level, message);

        List<ILoggingEvent> loggingEvents = listAppender.list;
        assertThat(loggingEvents).hasSize(1);
        ILoggingEvent event = loggingEvents.get(0);
        assertThat(event.getFormattedMessage()).isEqualTo(message);
        assertThat(event.getLevel()).isEqualTo(level);
    }

    @Test
    void testLogClientInteractionExceptionMessage() {
        assertThat(clientInteractionLogger).isInstanceOf(Logger.class);

        List<ILoggingEvent> loggingEvents = listAppender.list;
        assertThat(loggingEvents).isEmpty();

        Level level = Level.INFO;
        String message = "client interaction with exception message";
        try {
            throw new IllegalArgumentException("argument exception test 111");
        } catch (IllegalArgumentException exception) {
            fileSdkLogger.logClientInteraction(level, message, exception);
            loggingEvents = listAppender.list;
            assertThat(loggingEvents).hasSize(1);

            ILoggingEvent event = loggingEvents.get(0);
            assertThat(event.getFormattedMessage()).isEqualTo(message);
            assertThat(event.getLevel()).isEqualTo(level);
        }
    }

    @Test
    void testLogClientInteractionDurationIsZero() {
        assertThat(clientInteractionLogger).isInstanceOf(Logger.class);

        List<ILoggingEvent> loggingEvents = listAppender.list;
        assertThat(loggingEvents).isEmpty();

        Level level = Level.INFO;
        String message = "client interaction with duration message";
        ILoggingEvent event;

        try {
            throw new IllegalArgumentException("argument exception test with duration zero");
        } catch (IllegalArgumentException exception) {
            fileSdkLogger.logClientInteraction(level, message, Duration.ZERO, exception);
            loggingEvents = listAppender.list;
            assertThat(loggingEvents).hasSize(1);

            event = loggingEvents.get(0);
            assertThat(event.getFormattedMessage()).isEqualTo(message);
            assertThat(event.getLevel()).isEqualTo(level);
        }
    }

    @Test
    void testLogClientInteractionDurationIs1324() {
        assertThat(clientInteractionLogger).isInstanceOf(Logger.class);

        List<ILoggingEvent> loggingEvents = listAppender.list;
        assertThat(loggingEvents).isEmpty();

        Level level = Level.INFO;
        String message;
        ILoggingEvent event;

        try {
            throw new IllegalArgumentException("test exception with duration non zero");
        } catch (IllegalArgumentException exception) {
            message = "duration message";
            fileSdkLogger.logClientInteraction(level, message, Duration.millis(1324), exception);
            assertThat(loggingEvents).hasSize(1);

            event = loggingEvents.get(0);
            assertThat(event.getFormattedMessage()).isEqualTo("[Elapsed 1.324] " + message);
            assertThat(event.getLevel()).isEqualTo(level);
        }
    }

    @Test
    void testLogClientInteractionDurationIsNull() {
        assertThat(clientInteractionLogger).isInstanceOf(Logger.class);

        List<ILoggingEvent> loggingEvents = listAppender.list;
        assertThat(loggingEvents).isEmpty();

        Level level = Level.INFO;
        String message = "client interaction with duration is null";
        Duration interval = null;
        fileSdkLogger.logClientInteraction(level, message, interval, null);

        ILoggingEvent event = loggingEvents.get(0);
        assertThat(event.getFormattedMessage()).isEqualTo(message);
        assertThat(event.getLevel()).isEqualTo(level);
    }

    @Test
    void testLogClientInteractionWithEmptyArray() {
        assertThat(clientInteractionLogger).isInstanceOf(Logger.class);

        List<ILoggingEvent> loggingEvents = listAppender.list;
        assertThat(loggingEvents).isEmpty();

        Level level = Level.INFO;
        EventIdentifier[] eventsIds = {};
        String message = String.format("Empty: %s", ArrayUtils.toString(eventsIds));
        fileSdkLogger.logClientInteraction(level, message);

        ILoggingEvent event = loggingEvents.get(0);
        assertThat(event.getFormattedMessage()).isEqualTo(message);
        assertThat(event.getFormattedMessage()).isEqualTo("Empty: {}");
        assertThat(event.getLevel()).isEqualTo(level);
    }

    @Test
    void testLoggerLevelIsNull() {
        Exception e = assertThrows(IllegalArgumentException.class, () -> FileSdkLogger.getLevel(null));
        assertTrue(e.getMessage().contains("level"));
    }

    @Test
    void testLoggerLevelIsEmpty() {
        Exception e = assertThrows(IllegalArgumentException.class, () -> FileSdkLogger.getLevel(""));
        assertTrue(e.getMessage().contains("level"));
    }

    @Test
    void testLoggerLevelIsEmp() {
        Level level = FileSdkLogger.getLevel("foo bar");
        assertThat(level).isEqualTo(Level.OFF);
    }

    @Test
    void testAppenderTypeNonNull() {
        SdkLogAppenderType appenderTypeAlert = SdkLogAppenderType.ALERT;
        final String markerName = "marker";
        String appenderName = SdkLogAppenderType.getAppenderName(appenderTypeAlert, markerName);
        assertThat(appenderName).isEqualTo(SdkLogAppenderType.resolveAppenderName(appenderTypeAlert, markerName));
    }

    @Test
    void testAppenderTypeNull() {
        SdkLogAppenderType appenderTypeAlert = null;
        final String markerName = "marker";
        Exception e = assertThrows(IllegalArgumentException.class, () -> SdkLogAppenderType.getAppenderName(appenderTypeAlert, markerName));
        assertTrue(e.getMessage().contains("appenderType"));
    }

    @Test
    void testMarker() {
        SdkLogAppenderType appenderType = SdkLogAppenderType.TRAFFIC;
        final String markerName = "LiveOdds";
        Marker marker = appenderType.getMarker(markerName);
        assertThat(marker).isNotNull();
    }

    @Test
    void testGetAppenderType_InvalidCharacters() {
        final SdkLogAppenderType inputAppenderType = SdkLogAppenderType.ALERT;
        SdkLogAppenderType outputAppenderType = FileSdkLogger.getAppenderType(FileSdkLogger.ROOT_NS + inputAppenderType.name() + "\"[!@#$%^");
        assertThat(outputAppenderType).isEqualTo(inputAppenderType);
    }

    @Test
    void testGetAppenderType_InvalidName() {
        final SdkLogAppenderType inputAppenderType = SdkLogAppenderType.ALERT;
        final String suffix = "new";
        final String appenderName = FileSdkLogger.ROOT_NS + inputAppenderType.name() + "." + suffix;

        final String expected = "No enum constant " + inputAppenderType.getClass().getName() + "." + inputAppenderType.name() + suffix;
        Exception e = assertThrows(IllegalArgumentException.class, () -> FileSdkLogger.getAppenderType(appenderName));
        assertTrue(e.getMessage().contains(expected));
    }

    @Test
    void testDeletingOldFiles() throws Exception {
        Method cleanUpMethod = fileSdkLogger.getClass().getDeclaredMethod("oldLogsCleanup");
        cleanUpMethod.setAccessible(true);

        class FakeTimeProvider extends TimeProvider {

            @Override
            public DateTime getCurrentTime() {
                return DateTime.now().plus(Duration.millis(loggerSettings.getOldLogCleanupInterval().getMillis()));
            }

            @Override
            public DateTime getDateTime() {
                return getCurrentTime();
            }
        }

        final String trafficLogPath = loggerSettings.getLogPath() + File.separator + SdkLogAppenderType.TRAFFIC.getFileName();
        tmpDirectory.mkdirs();
        File trafficDirectory = new File(trafficLogPath);

        String fileNamePrefix = "oldFooInBar";
        File trafficLogFile = createFile(trafficLogPath, SdkLogAppenderType.TRAFFIC.getFileName() + FileSdkLogger.LOG_SUFFIX);
        File logFile = createFile(trafficLogPath, fileNamePrefix + FileSdkLogger.LOG_SUFFIX);
        File zipFile = createFile(trafficLogPath, fileNamePrefix + FileSdkLogger.ZIP_SUFFIX);

        Method getFilesOrDirectories = FileSdkLogger.class.getDeclaredMethod("getFilesOrDirectories", String.class, boolean.class);
        getFilesOrDirectories.setAccessible(true);
        String[] files = (String[]) getFilesOrDirectories.invoke(fileSdkLogger, trafficLogPath, false);
        Arrays.sort(files);
        assertThat(files).hasSize(3);
        assertThat(files[0]).endsWith(File.separator + trafficLogFile.getName());
        assertThat(files[1]).endsWith(File.separator + logFile.getName());
        assertThat(files[2]).endsWith(File.separator + zipFile.getName());

        TimeProvider.setCurrent(new FakeTimeProvider());
        setOldDate(logFile);
        setOldDate(zipFile);
        cleanUpMethod.invoke(fileSdkLogger);

        String[] trafficFiles = trafficDirectory.list();
        Assertions.assertNotNull(trafficFiles);
        assertThat(trafficFiles).isEmpty();
    }

    private File createFile(final String directoryPath, final String fileName) throws Exception {
        File fileDirectory = new File(directoryPath);
        fileDirectory.mkdirs();
        File file = new File(directoryPath + File.separator + fileName);
        FileOutputStream fileOutputStream = new FileOutputStream(file.getAbsolutePath());
        fileOutputStream.write(("foo in bar text" + fileName).getBytes());
        fileOutputStream.flush();
        fileOutputStream.close();
        return file;
    }

    @SuppressWarnings("all")
    private void setOldDate(File file) {
        file.setLastModified(DateTime.now().minus(Duration.millis(loggerSettings.getOldLogMaxAge().getMillis())).getMillis());
    }
}

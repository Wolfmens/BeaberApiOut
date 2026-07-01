import java.io.IOException;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.logging.*;

public class Main {

    private static final Logger logger = Logger.getLogger(Main.class.getName());

    static void main(String[] args) {
        setupLogger();
        logger.info("Старт приложения BenzaOut");
        new BeaberApiOutWorker().execute();
        logger.info("Завершение работы приложения");
    }

    private static void setupLogger() {
        Logger rootLogger = Logger.getLogger("");
        Path logPath = Path.of("reader.log").toAbsolutePath();

        FileHandler fileHandler = null;
        try {
            fileHandler = new FileHandler(logPath.toString(), true);
            fileHandler.setFormatter(new OneLineFormatter());
        } catch (IOException e) {
            logger.info("Не удалось настроить логгер");
            throw new RuntimeException(e);
        }

        rootLogger.addHandler(fileHandler);
        rootLogger.setUseParentHandlers(false);

        Thread.setDefaultUncaughtExceptionHandler((thread, throwable) -> {
            logger.log(Level.SEVERE, "Ошибка работы приложения: " + throwable.getMessage(), throwable);
            System.exit(1);
        });
    }

    static class OneLineFormatter extends Formatter {
        private static final DateTimeFormatter dtf =
                DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

        @Override
        public String format(LogRecord record) {
            return String.format(
                    "%s [%s] - %s%n",
                    LocalDateTime.now().format(dtf),
                    record.getLevel(),
                    record.getMessage()
            );
        }
    }
}

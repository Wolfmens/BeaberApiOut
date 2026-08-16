package client;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Properties;

public class AppProperties {

    public static final String baseBenzaUrl;
    public static final String baseServioUrl;
    public static final Integer company_id;
    public static final String username;
    public static final String password;

    static {
        Properties prop = new Properties();
        Path configPath = Paths.get("..", "application.properties").toAbsolutePath();

//        try (InputStream in = Files.newInputStream(configPath)) {
        try (InputStream in = AppProperties.class.getClassLoader()
                .getResourceAsStream("application.properties")) {
            if (in == null) {
                System.err.println("Файл application.properties не найден!");
                throw new RuntimeException();
            }

            prop.load(in);
        } catch (IOException e) {
            e.printStackTrace();
        }
        prop.putAll(System.getProperties());

        baseBenzaUrl = prop.getProperty("app.base-url.benza");
        baseServioUrl = prop.getProperty("app.base-url.servio");
        company_id = Integer.valueOf(prop.getProperty("app.company-id"));
        username = prop.getProperty("app.username");
        password = prop.getProperty("app.password");
    }
}

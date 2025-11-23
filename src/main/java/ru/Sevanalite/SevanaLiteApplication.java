package ru.Sevanalite;

import javafx.application.Application;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;
import ru.Sevanalite.app.GoogleSheetsApp;

@SpringBootApplication
public class SevanaLiteApplication {

    private static ConfigurableApplicationContext context;

    public static void main(String[] args) {
        // Сначала запускаем Spring БЕЗ веб-сервера
        context = new SpringApplicationBuilder(SevanaLiteApplication.class)
                .headless(false) // ВАЖНО для JavaFX
                .web(org.springframework.boot.WebApplicationType.NONE) // ОТКЛЮЧАЕМ веб-сервер
                .run(args);

        // Затем запускаем JavaFX
        Application.launch(GoogleSheetsApp.class, args);
    }

    public static ConfigurableApplicationContext getContext() {
        return context;
    }
}

package ru.Sevanalite;

import javafx.application.Application;
import lombok.Getter;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;
import ru.Sevanalite.app.GoogleSheetsApp;

@SpringBootApplication
public class SevanaLiteApplication {

    @Getter
    private static ConfigurableApplicationContext context;

    public static void main(String[] args) {
        // Запуск спринга без веб-сервера
        context = new SpringApplicationBuilder(SevanaLiteApplication.class)
                .headless(false)
                .web(org.springframework.boot.WebApplicationType.NONE)
                .run(args);

        // Запуск JavaFX
        Application.launch(GoogleSheetsApp.class, args);
    }


}

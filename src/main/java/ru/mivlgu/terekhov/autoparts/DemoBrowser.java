package ru.mivlgu.terekhov.autoparts;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.boot.web.servlet.context.ServletWebServerApplicationContext;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/** Открывает витрину на компьютере с Windows только при явном запуске из демоконфигурации. */
@Component
@ConditionalOnProperty(name = {"shop.demo", "shop.open-browser"}, havingValue = "true")
class DemoBrowser {
    private static final Logger LOG = LoggerFactory.getLogger(DemoBrowser.class);

    // Событие приходит после запуска Tomcat и загрузки демонстрационных данных в H2.
    @EventListener
    void openStore(ApplicationReadyEvent event) {
        if (!(event.getApplicationContext() instanceof ServletWebServerApplicationContext context)) {
            return;
        }
        String url = "http://127.0.0.1:" + context.getWebServer().getPort()
                + context.getServletContext().getContextPath() + "/";
        LOG.info("Магазин готов к работе: {}", url);
        for (String folder : List.of("ProgramFiles", "ProgramFiles(x86)", "LOCALAPPDATA")) {
            String root = System.getenv(folder);
            if (root == null || root.isBlank()) {
                continue;
            }
            Path chrome = Path.of(root, "Google", "Chrome", "Application", "chrome.exe");
            if (Files.isRegularFile(chrome)) {
                try {
                    new ProcessBuilder(chrome.toString(), url).start();
                    return;
                } catch (IOException ex) {
                    LOG.warn("Не удалось открыть Chrome: {}", ex.getMessage());
                }
            }
        }
        // Если Chrome отсутствует, передаём локальный адрес браузеру Windows.
        String windows = System.getenv("SystemRoot");
        if (windows != null) {
            try {
                new ProcessBuilder(Path.of(windows, "explorer.exe").toString(), url).start();
                return;
            } catch (IOException ignored) {
                LOG.warn("Браузер по умолчанию недоступен.");
            }
        }
        LOG.warn("Откройте магазин в браузере вручную: {}", url);
    }
}

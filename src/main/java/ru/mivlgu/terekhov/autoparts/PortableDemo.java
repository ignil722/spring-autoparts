package ru.mivlgu.terekhov.autoparts;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.TimeUnit;

/** Подготовка автономной демонстрации в Windows без установки СУБД и почтового сервера. */
final class PortableDemo {
    private static final String HOST = "127.0.0.1";

    private PortableDemo() { }

    static String[] prepare(String[] args) throws IOException {
        var flags = new ArrayList<>(Arrays.asList(args));
        if (!flags.contains("--shop.demo=true") || !flags.contains("--shop.portable=true")) return args;

        Files.createDirectories(Path.of("data"));
        flags.add("--server.address=" + HOST);
        flags.add("--spring.datasource.url=jdbc:h2:file:./data/autoparts");
        flags.add("--spring.datasource.username=sa");
        flags.add("--spring.datasource.password=");
        if (flags.stream().noneMatch(s -> s.startsWith("--server.port="))) {
            try (var socket = reserve(8130)) {
                flags.add("--server.port=" + socket.getLocalPort());
            }
        }
        try {
            startInbox(flags);
        } catch (IOException e) {
            // Отсутствие почтового модуля не мешает провести оплату и скачать PDF.
            flags.add("--shop.mail-enabled=false");
            System.err.println("Локальная почта не запущена. " + e.getMessage());
        }
        return flags.toArray(String[]::new);
    }

    private static ServerSocket reserve(int preferred) throws IOException {
        try {
            return new ServerSocket(preferred, 1, java.net.InetAddress.getByName(HOST));
        } catch (java.net.BindException occupied) {
            return new ServerSocket(0, 1, java.net.InetAddress.getByName(HOST));
        }
    }

    private static void startInbox(List<String> flags) throws IOException {
        Path exe = Path.of("portable", "mailpit", "mailpit.exe").toAbsolutePath();
        if (!Files.isRegularFile(exe)) throw new IOException("Не найден portable/mailpit/mailpit.exe");
        int smtp;
        int web;
        try (var first = reserve(1025); var second = reserve(8025)) {
            smtp = first.getLocalPort();
            web = second.getLocalPort();
        }
        var builder = new ProcessBuilder(exe.toString(), "--listen", HOST + ":" + web,
                "--smtp", HOST + ":" + smtp, "--database", "data/mailpit.sqlite");
        builder.environment().keySet().removeIf(k -> k.startsWith("MP_"));
        builder.redirectErrorStream(true).redirectOutput(
                ProcessBuilder.Redirect.appendTo(Path.of("data", "mailpit.log").toFile()));
        Process inbox = builder.start();
        Runtime.getRuntime().addShutdownHook(new Thread(() -> stop(inbox), "stop-local-mail"));
        for (int i = 0; i < 60 && inbox.isAlive(); i++) {
            try (var socket = new Socket()) {
                socket.connect(new InetSocketAddress(HOST, smtp), 150);
                flags.add("--spring.mail.host=" + HOST);
                flags.add("--spring.mail.port=" + smtp);
                flags.add("--spring.mail.username=");
                flags.add("--spring.mail.password=");
                flags.add("--spring.mail.properties.mail.smtp.auth=false");
                flags.add("--spring.mail.properties.mail.smtp.starttls.enable=false");
                flags.add("--shop.mail-enabled=true");
                System.out.println("Mailpit: http://" + HOST + ":" + web + "/");
                return;
            } catch (IOException waiting) {
                try { Thread.sleep(100); }
                catch (InterruptedException interrupted) {
                    Thread.currentThread().interrupt();
                    break;
                }
            }
        }
        stop(inbox);
        throw new IOException("Проверьте журнал data/mailpit.log.");
    }

    private static void stop(Process process) {
        if (!process.isAlive()) return;
        process.destroy();
        try {
            if (!process.waitFor(2, TimeUnit.SECONDS)) process.destroyForcibly();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            process.destroyForcibly();
        }
    }
}

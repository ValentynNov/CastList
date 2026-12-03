package ua.agency;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;

@SpringBootApplication
public class CastListApplication {
    private static final Logger log = LoggerFactory.getLogger(CastListApplication.class);

    public static void main(String[] args) {
        SpringApplication.run(CastListApplication.class, args);
    }

    @EventListener
    public void logFrontendAddress(ApplicationReadyEvent event) {
        String port = event.getApplicationContext().getEnvironment().getProperty("CASTLIST_HOST_PORT");
        if (port == null) {
            return;
        }
        if ("0".equals(port)) {
            log.info("CastList — перевірте адресу командою docker compose port app 8080");
        } else {
            log.info("CastList — http://127.0.0.1:{}/", port);
        }
    }
}

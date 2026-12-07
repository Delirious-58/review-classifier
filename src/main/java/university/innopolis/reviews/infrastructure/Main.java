package university.innopolis.reviews.infrastructure;

import university.innopolis.reviews.adapters.inbound.JsonCodec;
import university.innopolis.reviews.adapters.inbound.ReviewServer;
import university.innopolis.reviews.adapters.outbound.Counters;
import university.innopolis.reviews.adapters.outbound.DictionaryModel;
import university.innopolis.reviews.adapters.outbound.JsonlFileSink;
import university.innopolis.reviews.adapters.outbound.SafeAuditLog;
import university.innopolis.reviews.application.ClassifyReview;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.logging.FileHandler;
import java.util.logging.Logger;
import java.util.logging.SimpleFormatter;

public final class Main {
    private Main() {}
    public static void main(String[] args) {
        FileHandler logHandler = null;
        ReviewServer server = null;
        try {
            String configFile = System.getenv().getOrDefault("APP_CONFIG", "config/application.properties");
            AppConfig config = AppConfig.load(Path.of(configFile), System.getenv());
            // Load once; invalid/unavailable model prevents startup.
            var model = DictionaryModel.load(config.model(), config.threshold());
            var json = JsonCodec.createMapper();
            var store = new JsonlFileSink(config.results(), json);
            var queue = new JsonlFileSink(config.queue(), json);
            Files.createDirectories(config.log().getParent());
            Logger logger = Logger.getLogger("reviews.audit");
            logger.setUseParentHandlers(false);
            logHandler = new FileHandler(config.log().toString(), true);
            logHandler.setEncoding("UTF-8");
            logHandler.setFormatter(new SimpleFormatter());
            logger.addHandler(logHandler);
            var audit = new SafeAuditLog(logger);
            var counters = new Counters();
            var useCase = new ClassifyReview(model, store, queue, audit, counters);
            var settings = new ReviewServer.Settings(config.host(), config.port(), config.threads(),
                    config.maxId(), config.maxText(), config.maxBody());
            server = new ReviewServer(settings, json, useCase, audit, counters);
            ReviewServer runningServer = server;
            FileHandler runningLog = logHandler;
            Runtime.getRuntime().addShutdownHook(new Thread(() -> {
                runningServer.close();
                runningLog.close();
            }, "review-shutdown"));
            server.start();
        } catch (Exception e) {
            if (server != null) server.close();
            if (logHandler != null) logHandler.close();
            // Safe startup diagnostic; no review data or exception contents.
            Logger.getLogger("reviews.startup").severe("STARTUP_FAILED: check Java, configuration, model and output permissions");
            System.exit(1);
        }
    }
}

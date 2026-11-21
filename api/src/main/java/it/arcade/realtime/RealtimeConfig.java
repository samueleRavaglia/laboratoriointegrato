package it.arcade.realtime;

import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/** Attiva i compiti a orario di DashboardStream: il battito ogni 15 secondi e il riepilogo dopo nuove letture. */
@Configuration
@EnableScheduling
public class RealtimeConfig {
}

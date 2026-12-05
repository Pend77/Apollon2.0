package de.apollon.server.monitor;

import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/** Schaltet den Takt für den Monitorstrom ein (07 Phase C). */
@Configuration
@EnableScheduling
class Zeitplan {
}

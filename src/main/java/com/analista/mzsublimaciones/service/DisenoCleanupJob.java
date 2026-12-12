package com.analista.mzsublimaciones.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

@Component
public class DisenoCleanupJob {

    private static final Logger logger = LoggerFactory.getLogger(DisenoCleanupJob.class);

    private final DisenoService disenoService;

    public DisenoCleanupJob(DisenoService disenoService) {
        this.disenoService = disenoService;
    }

    @Scheduled(fixedDelay = 300_000, initialDelay = 30_000)
    public void eliminarDisenosVencidos() {
        int eliminados = disenoService.eliminarDisenosVencidos(LocalDateTime.now());
        if (eliminados > 0) {
            logger.info("Se eliminaron {} diseños temporales vencidos.", eliminados);
        }
    }
}

package com.neusoft.his.config;

import com.neusoft.his.app.TechItemAppService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

/** 启动时校验 TechItem 种子字典字段合法性（编码/类型/双语名/价格/执行科室），不合法直接阻断启动。 */
@Component
public class StartupCatalogValidator implements ApplicationRunner {

    private static final Logger LOGGER = LoggerFactory.getLogger(StartupCatalogValidator.class);

    private final TechItemAppService techItemAppService;

    public StartupCatalogValidator(TechItemAppService techItemAppService) {
        this.techItemAppService = techItemAppService;
    }

    @Override
    public void run(ApplicationArguments args) {
        int count = techItemAppService.validateCatalog();
        LOGGER.info("TechItem dictionary validated: {} items", count);
    }
}

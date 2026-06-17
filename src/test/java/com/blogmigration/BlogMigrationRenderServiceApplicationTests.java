package com.blogmigration;

import com.blogmigration.service.PlaywrightRenderService;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

@SpringBootTest
class BlogMigrationRenderServiceApplicationTests {

    @MockitoBean
    private PlaywrightRenderService playwrightRenderService;

    @Test
    void contextLoads() {
    }
}

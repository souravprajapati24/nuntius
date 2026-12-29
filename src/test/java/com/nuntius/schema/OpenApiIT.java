package com.nuntius.schema;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.nuntius.support.AbstractIntegrationTest;
import org.junit.jupiter.api.Test;

class OpenApiIT extends AbstractIntegrationTest {

    @Test
    void documentsEveryEndpointWithErrorShapes() throws Exception {
        mvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paths['/api/v1/notifications'].post").exists())
                .andExpect(jsonPath("$.paths['/api/v1/notifications'].post.responses['202']").exists())
                .andExpect(jsonPath("$.paths['/api/v1/notifications'].post.responses['400']").exists())
                .andExpect(jsonPath("$.paths['/api/v1/notifications'].post.responses['401']").exists())
                .andExpect(jsonPath("$.paths['/api/v1/notifications/{id}'].get").exists())
                .andExpect(jsonPath("$.paths['/api/v1/notifications/{id}'].get.responses['404']").exists())
                .andExpect(jsonPath("$.components.securitySchemes.bearerAuth").exists());
    }
}
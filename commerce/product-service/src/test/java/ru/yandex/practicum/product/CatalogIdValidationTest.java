package ru.yandex.practicum.product;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class CatalogIdValidationTest {
    @Autowired
    private MockMvc mvc;

    @ParameterizedTest
    @ValueSource(longs = {0, -1})
    void rejectsNonPositiveId(long id) throws Exception {
        mvc.perform(get("/api/products/{id}", id))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
        mvc.perform(get("/api/categories/{id}", id)).andExpect(status().isBadRequest());
        mvc.perform(get("/api/products/category/{id}", id)).andExpect(status().isBadRequest());
        mvc.perform(patch("/api/products/{id}", id).contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void returnsNotFoundForMissingPositiveId() throws Exception {
        mvc.perform(get("/api/products/{id}", Long.MAX_VALUE)).andExpect(status().isNotFound());
    }
}

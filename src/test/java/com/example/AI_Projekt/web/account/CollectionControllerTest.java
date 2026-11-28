package com.example.AI_Projekt.web.account;

import com.example.AI_Projekt.entity.CollectionItem;
import com.example.AI_Projekt.service.collection.CollectionService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrlPattern;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** PB-15 step 2: the collection page needs a login, prompts to link, and lists items. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@TestPropertySource(properties =
        "spring.datasource.url=jdbc:h2:mem:collection_page;MODE=MySQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1")
class CollectionControllerTest {

    @Autowired
    MockMvc mockMvc;
    @MockitoBean
    CollectionService collectionService;

    @Test
    void anonymousIsSentToLogin() throws Exception {
        mockMvc.perform(get("/account/collection").accept(MediaType.TEXT_HTML))   // a browser, so login redirect not 401
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrlPattern("**/login"));
    }

    @Test
    void unlinkedUserSeesALinkToSettings() throws Exception {
        when(collectionService.isLinked("anna")).thenReturn(false);

        mockMvc.perform(get("/account/collection").with(user("anna")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("href=\"/account/settings\"")));

        verify(collectionService, never()).listFor(any(), any(), any());
    }

    @Test
    void linkedUserSeesTheirItems() throws Exception {
        CollectionItem falcon = new CollectionItem();
        falcon.setItemType("SET");
        falcon.setItemRef("75192-1");
        falcon.setColorId(-1);
        falcon.setQuantity(2);
        when(collectionService.isLinked("anna")).thenReturn(true);
        when(collectionService.listFor("anna", null, null)).thenReturn(List.of(falcon));

        mockMvc.perform(get("/account/collection").with(user("anna")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("<td>75192-1</td>")))
                .andExpect(content().string(containsString("value=\"2\"")));   // quantity now lives in the edit form
    }

    // PB-15 step 3: filter by type

    @Test
    void typeParamIsPassedToTheService() throws Exception {
        when(collectionService.isLinked("anna")).thenReturn(true);
        when(collectionService.listFor("anna", "PART", null)).thenReturn(List.of());

        mockMvc.perform(get("/account/collection").param("type", "PART").with(user("anna")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("href=\"/account/collection?type=SET\"")));

        verify(collectionService).listFor("anna", "PART", null);
    }

    // PB-15 step 4: filter by theme

    @Test
    void themeParamIsParsedAndPassed() throws Exception {
        when(collectionService.isLinked("anna")).thenReturn(true);
        when(collectionService.listFor("anna", null, 158)).thenReturn(List.of());

        mockMvc.perform(get("/account/collection").param("theme", "158").with(user("anna")))
                .andExpect(status().isOk())
                .andExpect(model().attribute("themeId", 158));

        verify(collectionService).listFor("anna", null, 158);
    }

    // PB-15 step 5: edit quantity and notes

    @Test
    void postWithoutCsrfIsForbidden() throws Exception {
        mockMvc.perform(post("/account/collection/42").param("quantity", "3").with(user("anna")))
                .andExpect(status().isForbidden());

        verify(collectionService, never()).update(any(), any(), any(), any());
    }

    @Test
    void postSavesAndRedirectsWithSuccess() throws Exception {
        mockMvc.perform(post("/account/collection/42").with(csrf()).with(user("anna"))
                        .param("quantity", "3").param("notes", "box in attic"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/account/collection"))
                .andExpect(flash().attributeExists("success"));

        verify(collectionService).update("anna", 42, 3, "box in attic");
    }

    @Test
    void badInputShowsTheServiceMessage() throws Exception {
        doThrow(new IllegalArgumentException("Quantity must be at least 1."))
                .when(collectionService).update("anna", 42, 0, null);

        mockMvc.perform(post("/account/collection/42").with(csrf()).with(user("anna")).param("quantity", "0"))
                .andExpect(redirectedUrl("/account/collection"))
                .andExpect(flash().attribute("error", "Quantity must be at least 1."));
    }

    @Test
    void someoneElseSItemIs404() throws Exception {
        doThrow(new ResponseStatusException(HttpStatus.NOT_FOUND, "Item not found"))
                .when(collectionService).update("anna", 99, 1, null);

        mockMvc.perform(post("/account/collection/99").with(csrf()).with(user("anna")).param("quantity", "1"))
                .andExpect(status().isNotFound());
    }

    @Test
    void successFlashIsShownOnThePage() throws Exception {
        when(collectionService.isLinked("anna")).thenReturn(true);
        when(collectionService.listFor("anna", null, null)).thenReturn(List.of());

        mockMvc.perform(get("/account/collection").with(user("anna")).flashAttr("success", "Saved."))
                .andExpect(content().string(containsString("Saved.")));
    }

    @Test
    void badThemeIsIgnoredNotAnError() throws Exception {
        when(collectionService.isLinked("anna")).thenReturn(true);
        when(collectionService.listFor("anna", null, null)).thenReturn(List.of());

        mockMvc.perform(get("/account/collection").param("theme", "abc").with(user("anna")))
                .andExpect(status().isOk());

        verify(collectionService).listFor("anna", null, null);
    }
}

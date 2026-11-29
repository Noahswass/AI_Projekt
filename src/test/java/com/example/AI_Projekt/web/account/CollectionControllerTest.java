package com.example.AI_Projekt.web.account;

import com.example.AI_Projekt.entity.CollectionItem;
import com.example.AI_Projekt.rebrickable.RebrickableException;
import com.example.AI_Projekt.service.catalog.CatalogService;
import com.example.AI_Projekt.service.catalog.ThemeOption;
import com.example.AI_Projekt.service.collection.CollectionImportService;
import com.example.AI_Projekt.service.collection.CollectionRow;
import com.example.AI_Projekt.service.collection.CollectionService;
import com.example.AI_Projekt.service.collection.ImportResult;
import com.example.AI_Projekt.service.collection.RebrickableNotLinkedException;
import com.example.AI_Projekt.service.collection.RebrickableRelinkNeededException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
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
    @MockitoBean
    CollectionImportService collectionImportService;
    @MockitoBean
    CatalogService catalogService;      // unstubbed it returns no themes, like an empty catalog

    @Test
    void anonymousIsSentToLogin() throws Exception {
        mockMvc.perform(get("/account/collection").accept(MediaType.TEXT_HTML))   // a browser, so login redirect not 401
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login"));
    }

    @Test
    void unlinkedUserSeesALinkToSettings() throws Exception {
        when(collectionService.isLinked("anna")).thenReturn(false);

        mockMvc.perform(get("/account/collection").with(user("anna")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("href=\"/account/settings\"")));

        verify(collectionService, never()).rowsFor(any(), any(), any());
    }

    @Test
    void linkedUserSeesTheirItems() throws Exception {
        CollectionItem falcon = new CollectionItem();
        falcon.setItemType("SET");
        falcon.setItemRef("75192-1");
        falcon.setColorId(-1);
        falcon.setQuantity(2);
        when(collectionService.isLinked("anna")).thenReturn(true);
        when(collectionService.rowsFor("anna", null, null)).thenReturn(List.of(rowOf(falcon)));

        mockMvc.perform(get("/account/collection").with(user("anna")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString(">75192-1</span>")))
                .andExpect(content().string(containsString("value=\"2\"")));   // quantity now lives in the edit form
    }

    // PB-15 step 3: filter by type

    @Test
    void typeParamIsPassedToTheService() throws Exception {
        when(collectionService.isLinked("anna")).thenReturn(true);
        when(collectionService.rowsFor("anna", "PART", null)).thenReturn(List.of());

        mockMvc.perform(get("/account/collection").param("type", "PART").with(user("anna")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("href=\"/account/collection?type=SET\"")));

        verify(collectionService).rowsFor("anna", "PART", null);
    }

    // PB-15 step 4: filter by theme

    @Test
    void themeParamIsParsedAndPassed() throws Exception {
        when(collectionService.isLinked("anna")).thenReturn(true);
        when(collectionService.rowsFor("anna", null, 158)).thenReturn(List.of());

        mockMvc.perform(get("/account/collection").param("theme", "158").with(user("anna")))
                .andExpect(status().isOk())
                .andExpect(model().attribute("themeId", 158));

        verify(collectionService).rowsFor("anna", null, 158);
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
        when(collectionService.rowsFor("anna", null, null)).thenReturn(List.of());

        mockMvc.perform(get("/account/collection").with(user("anna")).flashAttr("success", "Saved."))
                .andExpect(content().string(containsString("Saved.")));
    }

    @Test
    void badThemeIsIgnoredNotAnError() throws Exception {
        when(collectionService.isLinked("anna")).thenReturn(true);
        when(collectionService.rowsFor("anna", null, null)).thenReturn(List.of());

        mockMvc.perform(get("/account/collection").param("theme", "abc").with(user("anna")))
                .andExpect(status().isOk());

        verify(collectionService).rowsFor("anna", null, null);
    }

    // Collection page polish, step 1: a way in and a way out

    @Test
    void pageHasTheSiteHeaderAndHeadingWhenNotLinked() throws Exception {
        when(collectionService.isLinked("anna")).thenReturn(false);

        mockMvc.perform(get("/account/collection").with(user("anna")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("class=\"site-plate\"")))      // the shared header
                .andExpect(content().string(containsString("href=\"/catalog/sets\"")))    // a way out
                .andExpect(content().string(containsString("My collection</h1>")));
    }

    @Test
    void headingIsShownWhenLinkedToo() throws Exception {
        when(collectionService.isLinked("anna")).thenReturn(true);
        when(collectionService.rowsFor("anna", null, null)).thenReturn(List.of());

        mockMvc.perform(get("/account/collection").with(user("anna")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("My collection</h1>")));
    }

    // Collection page polish, step 2: tabs with an active state, a filter that keeps the type

    private static final String ALL = "/account/collection";
    private static final String SETS = "/account/collection?type=SET";
    private static final String PARTS = "/account/collection?type=PART";

    /** Renders the page for a linked user with an empty collection. */
    private String pageFor(String type) throws Exception {
        when(collectionService.isLinked("anna")).thenReturn(true);
        when(collectionService.rowsFor(any(), any(), any())).thenReturn(List.of());
        var request = get("/account/collection").with(user("anna"));
        if (type != null) {
            request = request.param("type", type);
        }
        return mockMvc.perform(request)
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
    }

    /** The whole opening <a ...> tag that links to exactly this href. */
    private static String linkTo(String html, String href) {
        Matcher m = Pattern.compile("<a\\b[^>]*href=\"" + Pattern.quote(href) + "\"[^>]*>").matcher(html);
        assertThat(m.find()).as("a link to " + href).isTrue();
        return m.group();
    }

    @Test
    void allTabIsActiveWhenNoTypeIsChosen() throws Exception {
        String html = pageFor(null);

        assertThat(linkTo(html, ALL)).contains("active");
        assertThat(linkTo(html, SETS)).doesNotContain("active");
        assertThat(linkTo(html, PARTS)).doesNotContain("active");
        assertThat(html).contains("id=\"theme\"");             // the theme filter shows on All
        assertThat(html).doesNotContain("name=\"type\"");      // nothing to remember yet
    }

    @Test
    void setsTabIsActiveAndTheFilterRemembersTheType() throws Exception {
        String html = pageFor("SET");

        assertThat(linkTo(html, SETS)).contains("active");
        assertThat(linkTo(html, ALL)).doesNotContain("active");
        assertThat(html).contains("id=\"theme\"");
        assertThat(html).containsPattern("<input[^>]*name=\"type\"[^>]*value=\"SET\"");
    }

    @Test
    void partsTabIsActiveAndHidesTheThemeFilter() throws Exception {
        String html = pageFor("PART");

        assertThat(linkTo(html, PARTS)).contains("active");
        assertThat(linkTo(html, ALL)).doesNotContain("active");
        assertThat(html).doesNotContain("id=\"theme\"");        // parts have no theme
    }

    // Collection page polish, step 3: a real table

    /** A whole CSS class name, not part of a longer one (so "table-align-middle" is not "align-middle"). */
    private static String hasClass(String name) {
        return "class=\"[^\"]*(?<![\\w-])" + Pattern.quote(name) + "(?![\\w-])[^\"]*\"";
    }

    private static CollectionItem item(int id, String type, String ref, int colorId) {
        CollectionItem item = new CollectionItem();
        item.setId(id);
        item.setItemType(type);
        item.setItemRef(ref);
        item.setColorId(colorId);
        item.setQuantity(1);
        return item;
    }

    /** A row the way the catalog would describe an item it doesn't know: number as name, no picture or colour. */
    private static CollectionRow rowOf(CollectionItem item) {
        return new CollectionRow(item, item.getItemRef(), null, null, null);
    }

    private String pageWith(List<CollectionItem> items) throws Exception {
        return pageWithRows(items.stream().map(CollectionControllerTest::rowOf).toList());
    }

    private String pageWithRows(List<CollectionRow> rows) throws Exception {
        when(collectionService.isLinked("anna")).thenReturn(true);
        when(collectionService.rowsFor("anna", null, null)).thenReturn(rows);
        return mockMvc.perform(get("/account/collection").with(user("anna")))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
    }

    /** The whole opening <input ...> tag with this name. */
    private static String inputNamed(String html, String name) {
        Matcher m = Pattern.compile("<input\\b[^>]*name=\"" + name + "\"[^>]*>").matcher(html);
        assertThat(m.find()).as("an input named " + name).isTrue();
        return m.group();
    }

    // Step 7 replaced the step 3 table with cards; these check the cards

    @Test
    void cardShowsNamePictureAndPostsToItsOwnItem() throws Exception {
        CollectionItem falcon = item(42, "SET", "75192-1", -1);
        String html = pageWithRows(List.of(new CollectionRow(falcon, "Millennium Falcon", "https://img/falcon.jpg", null, null)));

        assertThat(html).containsPattern("<div[^>]*" + hasClass("card"));
        assertThat(html).contains("Millennium Falcon");
        assertThat(html).containsPattern("<img[^>]*src=\"https://img/falcon.jpg\"");
        assertThat(html).contains("action=\"/account/collection/42\"");
        assertThat(html).doesNotContain("<table");
    }

    @Test
    void cardWithoutPictureSaysSo() throws Exception {
        String html = pageWith(List.of(item(1, "PART", "99999", 4)));

        assertThat(html).contains("No picture");
        assertThat(html).doesNotContain("card-img-top");
    }

    @Test
    void partShowsItsColourAndASetDoesNot() throws Exception {
        String html = pageWithRows(List.of(
                new CollectionRow(item(1, "SET", "75192-1", -1), "Millennium Falcon", null, null, null),
                new CollectionRow(item(2, "PART", "3001", 4), "Brick 2 x 4", null, "Red", "C91A09")));

        assertThat(html).containsPattern("colour-dot\"[^>]*style=\"background-color: ?#C91A09");
        assertThat(html).contains(">Red</span>");
        assertThat(Pattern.compile("<span class=\"colour-dot\"").matcher(html).results().count())
                .as("one dot: only the part has a colour").isEqualTo(1);
    }

    @Test
    void quantityInputShowsTheCurrentQuantity() throws Exception {
        CollectionItem brick = item(7, "PART", "3001", 4);
        brick.setQuantity(14);

        assertThat(inputNamed(pageWith(List.of(brick)), "quantity")).contains("value=\"14\"");
    }

    @Test
    void editInputsAreStyledAndLabelled() throws Exception {
        String html = pageWith(List.of(item(1, "SET", "75192-1", -1)));

        for (String name : List.of("quantity", "notes")) {
            String tag = inputNamed(html, name);
            assertThat(tag).as(name).containsPattern(hasClass("form-control"));
            assertThat(tag).as(name).containsPattern("aria-label=\"[^\"]+\"");
        }
    }

    @Test
    void emptyCollectionShowsTheMessageButNoCards() throws Exception {
        String html = pageWith(List.of());

        assertThat(html).doesNotContain("row-cols-");
        assertThat(html).contains("No items yet");
    }

    @Test
    void narrowWidthRuleAndUnusedCssAreGone() throws Exception {
        String html = pageWith(List.of());

        assertThat(html).doesNotContain("max-width: 34rem");
        assertThat(html).doesNotContain(".link-tile");
        assertThat(html).contains(".link-status");              // still used by the not-linked block
    }

    // Collection page polish, step 4: Save keeps you where you were

    @Test
    void saveKeepsTypeAndThemeInTheRedirect() throws Exception {
        mockMvc.perform(post("/account/collection/42").with(csrf()).with(user("anna"))
                        .param("quantity", "3").param("type", "SET").param("theme", "158"))
                .andExpect(redirectedUrl("/account/collection?type=SET&theme=158"))
                .andExpect(flash().attributeExists("success"));
    }

    @Test
    void failedSaveKeepsTheFiltersToo() throws Exception {
        doThrow(new IllegalArgumentException("Quantity must be at least 1."))
                .when(collectionService).update("anna", 42, 0, null);

        mockMvc.perform(post("/account/collection/42").with(csrf()).with(user("anna"))
                        .param("quantity", "0").param("type", "SET").param("theme", "158"))
                .andExpect(redirectedUrl("/account/collection?type=SET&theme=158"))
                .andExpect(flash().attribute("error", "Quantity must be at least 1."));
    }

    @Test
    void badThemeAndBlankTypeAreDroppedFromTheRedirect() throws Exception {
        mockMvc.perform(post("/account/collection/42").with(csrf()).with(user("anna"))
                        .param("quantity", "3").param("type", " ").param("theme", "abc"))
                .andExpect(redirectedUrl("/account/collection"));
    }

    @Test
    void rowFormCarriesTheCurrentFilters() throws Exception {
        when(collectionService.isLinked("anna")).thenReturn(true);
        when(collectionService.rowsFor("anna", "SET", 158)).thenReturn(List.of(rowOf(item(1, "SET", "75192-1", -1))));

        String html = mockMvc.perform(get("/account/collection").with(user("anna"))
                        .param("type", "SET").param("theme", "158"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        Matcher form = Pattern.compile("(?s)<form\\b[^>]*action=\"/account/collection/1\".*?</form>").matcher(html);   // item 1's row
        assertThat(form.find()).as("a row form").isTrue();
        assertThat(form.group()).containsPattern("<input[^>]*name=\"type\"[^>]*value=\"SET\"");
        assertThat(form.group()).containsPattern("<input[^>]*name=\"theme\"[^>]*value=\"158\"");
    }

    // Collection page polish, step 5 part 1: the import endpoint

    private static final String IMPORT = "/account/collection/import";

    /** POSTs an import for anna and returns the error flash; fails unless it is a redirect back to the page. */
    private String importErrorWhen(RuntimeException thrown) throws Exception {
        doThrow(thrown).when(collectionImportService).importCollection("anna");   // doThrow: safe to re-stub
        return (String) mockMvc.perform(post(IMPORT).with(csrf()).with(user("anna")))
                .andExpect(redirectedUrl("/account/collection"))
                .andExpect(flash().attributeExists("error"))
                .andReturn().getFlashMap().get("error");
    }

    @Test
    void importSuccessShowsBothCounts() throws Exception {
        when(collectionImportService.importCollection("anna")).thenReturn(new ImportResult(12, 340));

        String text = (String) mockMvc.perform(post(IMPORT).with(csrf()).with(user("anna")))
                .andExpect(redirectedUrl("/account/collection"))
                .andReturn().getFlashMap().get("success");

        assertThat(text).contains("12").contains("340");
    }

    @Test
    void importWhenNotLinkedSaysSo() throws Exception {
        assertThat(importErrorWhen(new RebrickableNotLinkedException()))
                .containsIgnoringCase("not linked");
    }

    @Test
    void importWithRejectedTokenAsksToLinkAgain() throws Exception {
        assertThat(importErrorWhen(new RebrickableRelinkNeededException()))
                .containsIgnoringCase("again")
                .doesNotContainIgnoringCase("not linked");
    }

    @Test
    void importWhenRebrickableIsDownSaysTryLater() throws Exception {
        assertThat(importErrorWhen(new RebrickableException("Rebrickable did not respond", 503, null)))
                .containsIgnoringCase("try again")
                .doesNotContainIgnoringCase("settings");             // relinking won't fix an outage
    }

    @Test
    void aRealBugIsNotHiddenBehindAFriendlyMessage() {
        doThrow(new NullPointerException("bug")).when(collectionImportService).importCollection("anna");

        assertThatThrownBy(() -> mockMvc.perform(post(IMPORT).with(csrf()).with(user("anna"))))
                .hasRootCauseInstanceOf(NullPointerException.class);
    }

    @Test
    void eachImportErrorHasItsOwnMessage() throws Exception {
        String notLinked = importErrorWhen(new RebrickableNotLinkedException());
        String relink = importErrorWhen(new RebrickableRelinkNeededException());
        String down = importErrorWhen(new RebrickableException("Rebrickable did not respond", 503, null));

        assertThat(List.of(notLinked, relink, down)).doesNotHaveDuplicates();
    }

    @Test
    void importWithoutCsrfIsForbidden() throws Exception {
        mockMvc.perform(post(IMPORT).with(user("anna")))
                .andExpect(status().isForbidden());

        verify(collectionImportService, never()).importCollection(any());
    }

    // Collection page polish, step 5 part 2: the import button

    /** The whole <form ...> ... </form> that posts to the import URL, or null if there is none. */
    private static String importForm(String html) {
        Matcher m = Pattern.compile("(?s)<form\\b[^>]*action=\"" + IMPORT + "\"[^>]*>.*?</form>").matcher(html);
        return m.find() ? m.group() : null;
    }

    @Test
    void linkedPageHasAnImportFormWithCsrf() throws Exception {
        String form = importForm(pageWith(List.of()));

        assertThat(form).as("an import form").isNotNull();
        assertThat(form).containsPattern("<form[^>]*method=\"post\"");
        assertThat(form).contains("name=\"_csrf\"");                 // th:action added the token
        assertThat(importButtonLabel(form)).containsIgnoringCase("import").containsIgnoringCase("Rebrickable");
    }

    /** The text on the import form's submit button. */
    private static String importButtonLabel(String form) {
        Matcher m = Pattern.compile("(?s)<button\\b[^>]*>(.*?)</button>").matcher(form);
        assertThat(m.find()).as("a button in the import form").isTrue();
        return m.group(1).trim();
    }

    @Test
    void unlinkedPageHasNoImportForm() throws Exception {
        when(collectionService.isLinked("anna")).thenReturn(false);

        String html = mockMvc.perform(get("/account/collection").with(user("anna")))
                .andReturn().getResponse().getContentAsString();

        assertThat(importForm(html)).isNull();
    }

    @Test
    void emptyTextPointsAtTheImportButton() throws Exception {
        String html = pageWith(List.of());
        Matcher p = Pattern.compile("(?s)<p\\b[^>]*>\\s*No items yet.*?</p>").matcher(html);

        assertThat(p.find()).as("a 'No items yet' paragraph").isTrue();
        assertThat(p.group()).contains(importButtonLabel(importForm(html)));   // names the button word for word
    }

    @Test
    void importButtonComesBeforeTheTabs() throws Exception {
        String html = pageWith(List.of());

        assertThat(html.indexOf("action=\"" + IMPORT + "\"")).isNotNegative()
                .isLessThan(html.indexOf("nav-pills"));
    }

    @Test
    void themeDropdownListsTheThemes() throws Exception {
        when(catalogService.themeOptions()).thenReturn(List.of(new ThemeOption(158, "Star Wars")));

        String html = pageWith(List.of());

        assertThat(html).containsPattern("<option value=\"158\"[^>]*>Star Wars</option>");
    }

    // Simplify review: two small bugs

    @Test
    void myPageButtonInTheHeaderHasTheOutlineStyle() throws Exception {
        String html = pageWith(List.of());

        // same Bootstrap class as Login / Register / Log out; a typo here is silently ignored by the browser
        assertThat(html).containsPattern("<a class=\"[^\"]*\\bbtn-outline-light\\b[^\"]*\"[^>]*>My page</a>");
    }

    @Test
    void saveSaysUpdatedNotAdded() throws Exception {
        mockMvc.perform(post("/account/collection/42").with(csrf()).with(user("anna")).param("quantity", "2"))
                .andExpect(flash().attributeExists("success"))
                .andExpect(flash().attribute("success", not(containsString("added"))));
    }
}

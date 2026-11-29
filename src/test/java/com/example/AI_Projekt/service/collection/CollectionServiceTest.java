package com.example.AI_Projekt.service.collection;

import com.example.AI_Projekt.entity.AppUser;
import com.example.AI_Projekt.entity.CollectionItem;
import com.example.AI_Projekt.entity.LegoColour;
import com.example.AI_Projekt.entity.LegoSet;
import com.example.AI_Projekt.entity.Part;
import com.example.AI_Projekt.repository.AppUserRepo;
import com.example.AI_Projekt.repository.CollectionItemRepo;
import com.example.AI_Projekt.repository.LegoColourRepo;
import com.example.AI_Projekt.repository.LegoSetRepo;
import com.example.AI_Projekt.repository.PartRepo;
import com.example.AI_Projekt.service.account.RebrickableLinkService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * PB-15 step 1: plain unit test, no Spring. The repos and the link service are mocks.
 */
class CollectionServiceTest {

    private AppUserRepo appUserRepo;
    private CollectionItemRepo collectionItemRepo;
    private RebrickableLinkService rebrickableLinkService;
    private LegoSetRepo legoSetRepo;
    private PartRepo partRepo;
    private LegoColourRepo legoColourRepo;
    private CollectionService service;

    @BeforeEach
    void setUp() {
        appUserRepo = mock(AppUserRepo.class);
        collectionItemRepo = mock(CollectionItemRepo.class);
        rebrickableLinkService = mock(RebrickableLinkService.class);
        legoSetRepo = mock(LegoSetRepo.class);
        partRepo = mock(PartRepo.class);
        legoColourRepo = mock(LegoColourRepo.class);
        service = new CollectionService(appUserRepo, collectionItemRepo, rebrickableLinkService,
                legoSetRepo, partRepo, legoColourRepo);

        AppUser noah = new AppUser();
        noah.setId(7);
        when(appUserRepo.findByUsernameIgnoreCase("noah")).thenReturn(Optional.of(noah));
    }

    @Test
    void listForReturnsTheItemsOfThatUser() {
        CollectionItem falcon = new CollectionItem();
        falcon.setItemRef("75192-1");
        when(collectionItemRepo.findByUserId(7)).thenReturn(List.of(falcon));

        assertThat(service.listFor("noah", null, null)).containsExactly(falcon);
    }

    // PB-15 step 3: filter by type

    @Test
    void listForWithTypeUsesTheTypeQuery() {
        CollectionItem falcon = new CollectionItem();
        when(collectionItemRepo.findByUserIdAndItemType(7, "SET")).thenReturn(List.of(falcon));

        assertThat(service.listFor("noah", "SET", null)).containsExactly(falcon);
        verify(collectionItemRepo, never()).findByUserId(7);
    }

    // PB-15 step 4: filter by theme

    @Test
    void themeWinsOverType() {
        CollectionItem falcon = new CollectionItem();
        when(collectionItemRepo.findByUserIdAndThemeId(7, 158)).thenReturn(List.of(falcon));

        assertThat(service.listFor("noah", null, 158)).containsExactly(falcon);    // theme alone
        assertThat(service.listFor("noah", "PART", 158)).containsExactly(falcon);  // theme beats type
    }

    // PB-15 step 5: edit quantity and notes

    @Test
    void updateSavesQuantityAndNotes() {
        CollectionItem falcon = new CollectionItem();
        when(collectionItemRepo.findByIdAndUserId(42, 7)).thenReturn(Optional.of(falcon));

        service.update("noah", 42, 3, "box in attic");

        assertThat(falcon.getQuantity()).isEqualTo(3);
        assertThat(falcon.getNotes()).isEqualTo("box in attic");
        verify(collectionItemRepo).save(falcon);
    }

    @Test
    void updateOfSomeoneElsesItemIs404AndSavesNothing() {
        when(collectionItemRepo.findByIdAndUserId(42, 7)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.update("noah", 42, 3, null))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        e -> assertThat(e.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND));
        verify(collectionItemRepo, never()).save(any());
    }

    @Test
    void updateRejectsBadInputBeforeTouchingTheDatabase() {
        assertThatThrownBy(() -> service.update("noah", 42, 0, null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.update("noah", 42, null, null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.update("noah", 42, 1, "x".repeat(201)))
                .isInstanceOf(IllegalArgumentException.class);

        verify(collectionItemRepo, never()).findByIdAndUserId(any(), any());
    }

    @Test
    void listForUnknownUserThrows() {
        when(appUserRepo.findByUsernameIgnoreCase("ghost")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.listFor("ghost", null, null)).isInstanceOf(RuntimeException.class);
    }

    @Test
    void isLinkedPassesTheAnswerThrough() {
        when(rebrickableLinkService.isLinked("noah")).thenReturn(true);

        assertThat(service.isLinked("noah")).isTrue();
        assertThat(service.isLinked("other")).isFalse();
    }

    // Collection page polish, step 7: rows with names, pictures and colours

    private static CollectionItem owned(String type, String ref, int colorId) {
        CollectionItem item = new CollectionItem();
        item.setItemType(type);
        item.setItemRef(ref);
        item.setColorId(colorId);
        item.setQuantity(1);
        return item;
    }

    private static LegoSet set(String num, String name, String img) {
        LegoSet set = new LegoSet();
        set.setLegoSetNum(num);
        set.setName(name);
        set.setLegoSetImgUrl(img);
        return set;
    }

    private static Part part(String num, String name, String img) {
        Part part = new Part();
        part.setPartNum(num);
        part.setName(name);
        part.setPartImgUrl(img);
        return part;
    }

    private static LegoColour colour(int id, String name, String rgb) {
        LegoColour colour = new LegoColour();
        colour.setId(id);
        colour.setName(name);
        colour.setRgb(rgb);
        return colour;
    }

    @Test
    void rowsForAddsNamesPicturesAndColours() {
        CollectionItem falcon = owned("SET", "75192-1", -1);
        CollectionItem brick = owned("PART", "3001", 4);
        when(collectionItemRepo.findByUserId(7)).thenReturn(List.of(falcon, brick));
        when(legoSetRepo.findByLegoSetNumIn(any())).thenReturn(List.of(set("75192-1", "Millennium Falcon", "falcon.jpg")));
        when(partRepo.findByPartNumIn(any())).thenReturn(List.of(part("3001", "Brick 2 x 4", "brick.jpg")));
        when(legoColourRepo.findAllById(any())).thenReturn(List.of(colour(4, "Red", "C91A09")));

        List<CollectionRow> rows = service.rowsFor("noah", null, null);

        assertThat(rows).containsExactly(
                new CollectionRow(falcon, "Millennium Falcon", "falcon.jpg", null, null),
                new CollectionRow(brick, "Brick 2 x 4", "brick.jpg", "Red", "C91A09"));
    }

    @Test
    void rowsForFallsBackToTheNumberWhenTheCatalogDoesNotKnowIt() {
        CollectionItem unknown = owned("PART", "99999", 4);
        when(collectionItemRepo.findByUserId(7)).thenReturn(List.of(unknown));
        when(partRepo.findByPartNumIn(any())).thenReturn(List.of());       // not synced yet
        when(legoColourRepo.findAllById(any())).thenReturn(List.of());

        assertThat(service.rowsFor("noah", null, null))
                .containsExactly(new CollectionRow(unknown, "99999", null, null, null));
    }

    @Test
    void rowsForUsesOneQueryPerTableNotOnePerItem() {
        List<CollectionItem> many = new java.util.ArrayList<>();
        for (int i = 0; i < 50; i++) {
            many.add(owned("PART", "part-" + i, i));
            many.add(owned("SET", "set-" + i, -1));
        }
        when(collectionItemRepo.findByUserId(7)).thenReturn(many);

        assertThat(service.rowsFor("noah", null, null)).hasSize(100);

        verify(legoSetRepo, times(1)).findByLegoSetNumIn(any());
        verify(partRepo, times(1)).findByPartNumIn(any());
        verify(legoColourRepo, times(1)).findAllById(any());
        verify(partRepo, never()).findByPartNum(any());                   // no one-by-one lookups
        verify(legoSetRepo, never()).findByLegoSetNum(any());
    }

    @Test
    void rowsForPassesTheFiltersOnToListFor() {
        when(collectionItemRepo.findByUserIdAndItemType(7, "PART")).thenReturn(List.of(owned("PART", "3001", 4)));

        assertThat(service.rowsFor("noah", "PART", null)).hasSize(1);
        verify(collectionItemRepo).findByUserIdAndItemType(7, "PART");
    }
}

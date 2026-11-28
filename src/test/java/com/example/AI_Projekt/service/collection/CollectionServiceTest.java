package com.example.AI_Projekt.service.collection;

import com.example.AI_Projekt.entity.AppUser;
import com.example.AI_Projekt.entity.CollectionItem;
import com.example.AI_Projekt.repository.AppUserRepo;
import com.example.AI_Projekt.repository.CollectionItemRepo;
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
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * PB-15 step 1: plain unit test, no Spring. The repos and the link service are mocks.
 */
class CollectionServiceTest {

    private AppUserRepo appUserRepo;
    private CollectionItemRepo collectionItemRepo;
    private RebrickableLinkService rebrickableLinkService;
    private CollectionService service;

    @BeforeEach
    void setUp() {
        appUserRepo = mock(AppUserRepo.class);
        collectionItemRepo = mock(CollectionItemRepo.class);
        rebrickableLinkService = mock(RebrickableLinkService.class);
        service = new CollectionService(appUserRepo, collectionItemRepo, rebrickableLinkService);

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
}

package com.example.AI_Projekt.repository;

import com.example.AI_Projekt.entity.AppUser;
import com.example.AI_Projekt.entity.CollectionItem;
import com.example.AI_Projekt.entity.LegoSet;
import com.example.AI_Projekt.entity.Role;
import com.example.AI_Projekt.entity.Theme;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * PB-15 step 4: the theme query against a real (H2) database, so the join itself is tested.
 * Each test runs in a transaction that is rolled back afterwards.
 */
@SpringBootTest
@ActiveProfiles("test")
@TestPropertySource(properties =
        "spring.datasource.url=jdbc:h2:mem:collectionrepo;MODE=MySQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1")
@Transactional
class CollectionItemRepoTest {

    @Autowired CollectionItemRepo collectionItemRepo;
    @Autowired AppUserRepo appUserRepo;
    @Autowired ThemeRepo themeRepo;
    @Autowired LegoSetRepo legoSetRepo;

    @Test
    void themeQueryReturnsOnlyThatUsersSetsInThatTheme() {
        theme(158, "Star Wars");
        theme(721, "Icons");
        set("75192-1", 158);
        set("10294-1", 721);

        Integer noah = user("noah");
        Integer anna = user("anna");
        item(noah, "SET", "75192-1");    // ✅ right user, right theme
        item(noah, "SET", "10294-1");    // ✗ other theme
        item(noah, "PART", "3001");      // ✗ a part has no theme
        item(anna, "SET", "75192-1");    // ✗ other user

        List<CollectionItem> found = collectionItemRepo.findByUserIdAndThemeId(noah, 158);

        assertThat(found).extracting(CollectionItem::getItemRef).containsExactly("75192-1");
        assertThat(found).extracting(CollectionItem::getUserId).containsOnly(noah);
    }

    private void theme(int id, String name) {
        Theme t = new Theme();
        t.setId(id);
        t.setName(name);
        themeRepo.save(t);
    }

    private void set(String setNum, int themeId) {
        LegoSet s = new LegoSet();
        s.setLegoSetNum(setNum);
        s.setName(setNum);
        s.setThemeId(themeId);
        legoSetRepo.save(s);
    }

    private Integer user(String name) {
        AppUser u = new AppUser();
        u.setUsername(name);
        u.setPasswordHash("x");
        u.setRole(Role.USER);
        return appUserRepo.save(u).getId();
    }

    private void item(Integer userId, String type, String ref) {
        CollectionItem c = new CollectionItem();
        c.setUserId(userId);
        c.setItemType(type);
        c.setItemRef(ref);
        c.setColorId(-1);
        c.setQuantity(1);
        collectionItemRepo.save(c);
    }
}

package com.example.AI_Projekt.web.account;

import com.example.AI_Projekt.rebrickable.RebrickableException;
import com.example.AI_Projekt.service.catalog.CatalogService;
import com.example.AI_Projekt.service.collection.*;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequiredArgsConstructor
public class CollectionController {
    private final CollectionService collectionService;
    private final CatalogService catalogService;
    private final CollectionImportService collectionImportService;

    @PostMapping("/account/collection/import")
    public String importCollection(Authentication authentication, RedirectAttributes redirect) {
        try {
            ImportResult result = collectionImportService.importCollection(authentication.getName());
            redirect.addFlashAttribute("success",
                    "Imported " + result.sets() + " sets and " + result.parts() + " parts from Rebrickable.");
        } catch (RebrickableNotLinkedException notLnkdEx) {
            redirect.addFlashAttribute("error", "Your Rebrickable account is not linked. Link it in Settings.");
        } catch (RebrickableRelinkNeededException rLnkEx) {
            redirect.addFlashAttribute("error", "Rebrickable no longer accepts your login. Link your account again in Settings.");
        } catch (RebrickableException rBrckEx) {
            redirect.addFlashAttribute("error", "Rebrickable did not answer. Try again in a minute.");
        }
        return "redirect:/account/collection";
    }

   @GetMapping("/account/collection")
    public String getAccountCollectionPage(Authentication authentication, Model model, @RequestParam(required = false) String type, @RequestParam(required = false) String theme) {
       model.addAttribute("linked", collectionService.isLinked(authentication.getName()));
       Integer themeId = toInteger(theme);
       if (collectionService.isLinked(authentication.getName())) {
           model.addAttribute("items",collectionService.rowsFor(authentication.getName(), type, themeId));
           model.addAttribute("type",type);
           model.addAttribute("themeId", themeId);
           model.addAttribute("themes", catalogService.themeOptions());
       }
       return "account/collection";
    }

    @PostMapping("/account/collection/{id}")
    public String updateItem(Authentication authentication,
                             @PathVariable Integer id,
                             @RequestParam Integer quantity,
                             @RequestParam(required = false) String notes,
                             @RequestParam(required = false) String type,
                             @RequestParam(required = false) String theme,
                             RedirectAttributes redirect) {
       try {
           collectionService.update(authentication.getName(), id, quantity, notes);
           redirect.addFlashAttribute("success", "Item has been added to your collection");
       } catch (IllegalArgumentException illArgEx) {
           redirect.addFlashAttribute("error", illArgEx.getMessage());
       }
       if (type != null && !type.isBlank())
           redirect.addAttribute("type", type);
       if (toInteger(theme) != null)
           redirect.addAttribute("theme", theme);
        return "redirect:/account/collection";
    }

    private Integer toInteger(String text) {
        if (text == null || text.isBlank()) {
            return null;
        }
        try {
            return Integer.valueOf(text.trim());
        } catch (NumberFormatException ex) {
            return null;
        }
    }



}

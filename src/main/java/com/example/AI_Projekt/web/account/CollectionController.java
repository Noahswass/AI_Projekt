package com.example.AI_Projekt.web.account;

import com.example.AI_Projekt.service.catalog.CatalogService;
import com.example.AI_Projekt.service.collection.CollectionService;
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

   @GetMapping("/account/collection")
    public String getAccountCollectionPage(Authentication authentication, Model model, @RequestParam(required = false) String type, @RequestParam(required = false) String theme) {
       model.addAttribute("linked", collectionService.isLinked(authentication.getName()));
       Integer themeId = toInteger(theme);
       if (collectionService.isLinked(authentication.getName())) {
           model.addAttribute("items",collectionService.listFor(authentication.getName(), type, themeId));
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
                             @RequestParam(required = false) String notes, RedirectAttributes redirect) {
       try {
           collectionService.update(authentication.getName(), id, quantity, notes);
           redirect.addFlashAttribute("success", "Item has been added to your collection");
       } catch (IllegalArgumentException ilglArgEx) {
           redirect.addFlashAttribute("error", ilglArgEx.getMessage());
       }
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

package com.example.stocklab.web;

import com.example.stocklab.service.ProductService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/** 구매자 화면. */
@Controller
public class ShopController {

    private final ProductService productService;

    public ShopController(ProductService productService) {
        this.productService = productService;
    }

    @GetMapping("/")
    public String home() {
        return "redirect:/shop";
    }

    @GetMapping("/shop")
    public String list(Model model) {
        model.addAttribute("products", productService.list());
        return "shop/list";
    }

    @GetMapping("/shop/products/{id}")
    public String detail(@PathVariable Long id, Model model) {
        model.addAttribute("product", productService.get(id));
        return "shop/detail";
    }

    @PostMapping("/shop/products/{id}/buy")
    public String buy(@PathVariable Long id, RedirectAttributes redirect) {
        // TODO 실습에서 만든 차감 서비스를 여기서 부릅니다. 성공이면 "ok", 품절이면 "soldout"
        redirect.addFlashAttribute("result", "todo");
        return "redirect:/shop/products/" + id;
    }
}

package com.example.stocklab.web;

import com.example.stocklab.service.ProductService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

/** 판매자 화면. 상품 등록, 재고 바꾸기, 삭제. */
@Controller
public class AdminController {

    private final ProductService productService;

    public AdminController(ProductService productService) {
        this.productService = productService;
    }

    @GetMapping("/admin/products")
    public String list(Model model) {
        model.addAttribute("products", productService.list());
        return "admin/products";
    }

    @PostMapping("/admin/products")
    public String create(@RequestParam String name, @RequestParam int stock) {
        productService.create(name, stock);
        return "redirect:/admin/products";
    }

    @PostMapping("/admin/products/{id}")
    public String update(@PathVariable Long id, @RequestParam String name, @RequestParam int stock) {
        productService.update(id, name, stock);
        return "redirect:/admin/products";
    }

    @PostMapping("/admin/products/{id}/delete")
    public String delete(@PathVariable Long id) {
        productService.delete(id);
        return "redirect:/admin/products";
    }
}

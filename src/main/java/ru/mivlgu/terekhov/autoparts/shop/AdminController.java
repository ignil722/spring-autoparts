package ru.mivlgu.terekhov.autoparts.shop;

import java.io.IOException;
import java.time.LocalDate;
import jakarta.validation.Valid;
import org.springframework.http.*;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import static ru.mivlgu.terekhov.autoparts.shop.ShopDtos.*;

@Controller
@RequestMapping("/admin")
class AdminController {
    private final CatalogService catalog;
    private final ReportService reports;
    private final ReportExporter exporter;

    AdminController(CatalogService catalog, ReportService reports, ReportExporter exporter) {
        this.catalog = catalog;
        this.reports = reports;
        this.exporter = exporter;
    }

    @GetMapping({"", "/products"})
    String inventory(Model model) {
        model.addAttribute("products", catalog.browse(null, null, true));
        return "admin-products";
    }

    @GetMapping("/products/new")
    String newProduct(Model model) {
        model.addAttribute("productForm", new ProductForm(null, "", "", "", "placeholder.png", null));
        return editor(model, null);
    }

    @GetMapping("/products/{id}")
    String editForm(@PathVariable long id, Model model) {
        var item = catalog.detail(id, true);
        model.addAttribute("productForm", new ProductForm(item.categoryId(), item.sku(), item.name(),
                item.description(), item.image(), item.price()));
        return editor(model, id);
    }

    @PostMapping({"/products", "/products/{id}"})
    String save(@PathVariable(required = false) Long id, @Valid @ModelAttribute ProductForm productForm,
                BindingResult binding, Model model) {
        if (binding.hasErrors()) {
            return editor(model, id);
        }
        try {
            if (id == null) {
                return productRedirect(catalog.create(productForm));
            }
            catalog.edit(id, productForm);
        } catch (ShopException error) {
            if (error.status() == HttpStatus.NOT_FOUND) {
                throw error;
            }
            binding.reject("product", error.getMessage());
            return editor(model, id);
        }
        return productRedirect(id);
    }

    @PostMapping("/products/{id}/stock")
    String stock(@PathVariable long id, @Valid @ModelAttribute StockChange change) {
        catalog.adjust(id, change.delta());
        return productRedirect(id);
    }

    @PostMapping("/products/{id}/archive")
    String archive(@PathVariable long id) {
        catalog.archive(id);
        return "redirect:/admin/products";
    }

    @GetMapping("/reports")
    String reports(@RequestParam(required = false) LocalDate from, @RequestParam(required = false) LocalDate to,
                   @RequestParam(required = false) LocalDate asOf, Model model) {
        model.addAttribute("report", reports.report(reports.filters(from, to, asOf)));
        return "reports";
    }

    @GetMapping("/reports/{format}")
    ResponseEntity<byte[]> export(@PathVariable String format, @RequestParam(required = false) LocalDate from,
                                  @RequestParam(required = false) LocalDate to,
                                  @RequestParam(required = false) LocalDate asOf) throws IOException {
        var report = reports.report(reports.filters(from, to, asOf));
        return switch (format) {
            case "pdf" -> attachment("pdf", MediaType.APPLICATION_PDF, exporter.pdf(report));
            case "xlsx" -> attachment("xlsx", MediaType.parseMediaType(
                    "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"), exporter.xlsx(report));
            default -> throw ShopException.missing("Формат отчёта не найден");
        };
    }

    private ResponseEntity<byte[]> attachment(String extension, MediaType type, byte[] bytes) {
        return ResponseEntity.ok().contentType(type).header(HttpHeaders.CONTENT_DISPOSITION,
                ContentDisposition.attachment().filename("autoparts-report." + extension).build().toString()).body(bytes);
    }

    private String editor(Model model, Long id) {
        model.addAttribute("categories", catalog.categories());
        model.addAttribute("productId", id);
        if (id != null) {
            model.addAttribute("product", catalog.detail(id, true));
            model.addAttribute("movements", catalog.movements(id));
        }
        return "admin-edit";
    }

    private String productRedirect(long id) {
        return "redirect:/admin/products/" + id;
    }
}


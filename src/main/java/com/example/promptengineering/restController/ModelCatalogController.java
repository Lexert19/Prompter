package com.example.promptengineering.restController;

import com.example.promptengineering.dto.AddCatalogModelRequest;
import com.example.promptengineering.dto.AddedModelResponse;
import com.example.promptengineering.dto.CatalogModelDto;
import com.example.promptengineering.entity.Model;
import com.example.promptengineering.entity.User;
import com.example.promptengineering.exception.ValidationException;
import com.example.promptengineering.service.ModelCatalogService;
import com.example.promptengineering.service.ModelService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/models/catalog")
@RequiredArgsConstructor
public class ModelCatalogController {

    private static final int MIN_PAGE_SIZE = 1;
    private static final int MAX_PAGE_SIZE = 100;

    private final ModelCatalogService catalogService;
    private final ModelService modelService;

    @GetMapping
    public List<CatalogModelDto> search(@RequestParam(required = false) String query,
                                        @RequestParam(defaultValue = "25") int limit) {
        int pageSize = Math.clamp(limit, MIN_PAGE_SIZE, MAX_PAGE_SIZE);
        return catalogService.search(query).stream().limit(pageSize).toList();
    }

    @PostMapping
    public AddedModelResponse add(@RequestBody AddCatalogModelRequest request,
                                  @AuthenticationPrincipal User user) throws ValidationException {
        Model model = modelService.addUserModelFromCatalog(request.catalogId(), user);
        return toResponse(model);
    }

    private AddedModelResponse toResponse(Model model) {
        return new AddedModelResponse(
                model.getId(),
                model.getName(),
                model.getText(),
                model.getProvider(),
                model.getUrl(),
                model.getPointsPerInput(),
                model.getPointsPerOutput(),
                model.getType()
        );
    }
}

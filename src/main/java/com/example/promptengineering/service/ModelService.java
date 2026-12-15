package com.example.promptengineering.service;

import com.example.promptengineering.dto.CatalogModelDto;
import com.example.promptengineering.dto.ModelDto;
import com.example.promptengineering.entity.Model;
import com.example.promptengineering.entity.User;
import com.example.promptengineering.exception.UserSecurityException;
import com.example.promptengineering.exception.ValidationException;
import com.example.promptengineering.model.Strategy;
import com.example.promptengineering.repository.ModelRepository;
import com.example.promptengineering.repository.UserRepository;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.transaction.Transactional;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.io.InputStream;
import java.util.List;
import java.util.Optional;

@Service
@Slf4j
public class ModelService {
    private static final String CATALOG_STRATEGY = "OPENAI";
    private static final String CATALOG_MODEL_TYPE = "chat";

    private final UserRepository userRepository;
    private final ModelRepository modelRepository;
    private final ModelCatalogService catalogService;
    private final int maxModelsPerUser;
    private final String adminEmail;

    public ModelService(UserRepository userRepository, ModelRepository modelRepository, ModelCatalogService catalogService,
                        @Value("${app.max.models.per.user}") int maxModelsPerUser,
                        @Value("${admin.email}") String adminEmail) {
        this.userRepository = userRepository;
        this.modelRepository = modelRepository;
        this.catalogService = catalogService;
        this.maxModelsPerUser = maxModelsPerUser;
        this.adminEmail = adminEmail;
    }

    public List<Model> getUserModels(User user) {
        return modelRepository.findByUser(user);
    }

    public List<Model> getGlobalModels() {
        return this.modelRepository.findByGlobal(true);
    }

    @Transactional
    public Model addUserModelFromCatalog(String catalogId, User user) throws ValidationException {
        CatalogModelDto catalogDto = catalogService.findById(catalogId)
                .orElseThrow(() -> new ValidationException("Model not found in catalog: " + catalogId));

        Model model = new Model();
        model.setName(catalogDto.id());
        model.setText(catalogDto.name());
        model.setProvider(catalogDto.provider());
        model.setUrl(ModelCatalogService.CHAT_COMPLETIONS_URL);
        model.setType(catalogDto.type());
        model.setPointsPerInput(catalogDto.promptPrice());
        model.setPointsPerOutput(catalogDto.completionPrice());
        model.setUser(user);

        return modelRepository.save(model);
    }

    private Model toUserModel(CatalogModelDto catalogModel, User user) {
        Model model = new Model(catalogModel.name(), catalogModel.description(),
                ModelCatalogService.PROVIDER, ModelCatalogService.CHAT_COMPLETIONS_URL,
                CATALOG_MODEL_TYPE, user);
        model.setGlobal(false);
        model.setProviderStrategy(Strategy.fromString(CATALOG_STRATEGY));
        model.setPointsPerInput(catalogModel.promptPrice());
        model.setPointsPerOutput(catalogModel.completionPrice());
        return model;
    }

    public User addUserModel(ModelDto modelDto, User user) throws ValidationException {
        long currentCount = modelRepository.countByUser(user);
        if (currentCount >= maxModelsPerUser) {
            throw new ValidationException(
                    "User cannot have more than " + maxModelsPerUser + " models.");
        }

        Model model = new Model(modelDto.getName(), modelDto.getText(),
                modelDto.getProvider(), modelDto.getUrl(), modelDto.getType(), user);
        model.setGlobal(false);
        model.setProviderStrategy(Strategy.fromString(modelDto.getProviderStrategy()));
        modelRepository.save(model);
        return userRepository.save(user);
    }

    @Transactional
    public void deleteUserModel(Long id, User user) {
        Optional<Model> model = this.getModel(id);
        if (model.isPresent() && model.get().getUser().getId().equals(user.getId())) {
            modelRepository.delete(model.get());
        } else {
            throw new UserSecurityException("This is not your model.");
        }
    }

    public void editUserModel(Model model, ModelDto modelDto) {
        model.setName(modelDto.getName());
        model.setText(modelDto.getText());
        model.setProvider(modelDto.getProvider());
        model.setUrl(modelDto.getUrl());
        model.setType(modelDto.getType());
        modelRepository.save(model);
    }
    public Optional<Model> getModel(Long id) {
        return modelRepository.findById(id);
    }

}

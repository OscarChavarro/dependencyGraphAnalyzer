package backend.infrastructure.http.controller;

import backend.application.port.in.LoadStructureNodeColorsUseCase;
import backend.application.port.in.SaveStructureNodeColorsUseCase;
import backend.domain.model.GraphModelGenerator;
import backend.domain.model.StructureNodeColorModel;
import backend.infrastructure.http.dto.SaveStructureNodeColorsRequest;
import backend.infrastructure.http.dto.StructureNodeColorDto;
import backend.infrastructure.http.dto.StructureNodeColorsResponse;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Background colors of the top level nodes of the structure graph, stored per project. */
@RestController
@RequestMapping("/v1/structureNodeColors")
public class StructureNodeColorsController {
    private final LoadStructureNodeColorsUseCase loadStructureNodeColorsUseCase;
    private final SaveStructureNodeColorsUseCase saveStructureNodeColorsUseCase;

    public StructureNodeColorsController(
            LoadStructureNodeColorsUseCase loadStructureNodeColorsUseCase,
            SaveStructureNodeColorsUseCase saveStructureNodeColorsUseCase) {
        this.loadStructureNodeColorsUseCase = loadStructureNodeColorsUseCase;
        this.saveStructureNodeColorsUseCase = saveStructureNodeColorsUseCase;
    }

    @GetMapping
    public StructureNodeColorsResponse load(
            @RequestParam("generator") GraphModelGenerator generator,
            @RequestParam("projectId") String projectId) {
        List<StructureNodeColorModel> colors = loadStructureNodeColorsUseCase.execute(generator, projectId);
        return toResponse(generator, projectId.trim(), colors);
    }

    @PutMapping
    public StructureNodeColorsResponse save(@Valid @RequestBody SaveStructureNodeColorsRequest request) {
        List<StructureNodeColorModel> colors = request.colors().stream()
                .map(color -> new StructureNodeColorModel(color.nodeName(), color.color()))
                .toList();
        List<StructureNodeColorModel> saved = saveStructureNodeColorsUseCase.execute(
                request.generator(),
                request.projectId(),
                colors);
        return toResponse(request.generator(), request.projectId().trim(), saved);
    }

    private StructureNodeColorsResponse toResponse(
            GraphModelGenerator generator,
            String projectId,
            List<StructureNodeColorModel> colors) {
        return new StructureNodeColorsResponse(
                generator,
                projectId,
                colors.stream()
                        .map(color -> new StructureNodeColorDto(color.nodeName(), color.color()))
                        .toList());
    }
}

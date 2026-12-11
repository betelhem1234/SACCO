package com.example.ngrxcrud.api.controller;

import com.example.ngrxcrud.api.model.SavingType;
import com.example.ngrxcrud.api.model.SavingTypeAmountHistory;
import com.example.ngrxcrud.api.repository.SavingRepository;
import com.example.ngrxcrud.api.repository.SavingTypeRepository;
import com.example.ngrxcrud.api.service.SavingTypeService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/saving-types")
@CrossOrigin(origins = "*")
public class SavingTypeController {

    @Autowired
    private SavingTypeRepository savingTypeRepository;

    @Autowired
    private SavingRepository savingRepository;

    @Autowired
    private SavingTypeService savingTypeService;

    @GetMapping
    @PreAuthorize("hasAuthority('SAVING_TYPE_READ') or hasAuthority('SAVING_READ')")
    public List<SavingType> getAllSavingTypes() {
        return savingTypeRepository.findAll();
    }

    @PostMapping
    @PreAuthorize("hasAuthority('SAVING_TYPE_CREATE')")
    public SavingType addSavingType(@RequestBody SavingType savingType) {
        return savingTypeService.createSavingType(savingType);
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority('SAVING_TYPE_UPDATE')")
    public SavingType updateSavingType(@PathVariable UUID id, @RequestBody SavingType savingType) {
        return savingTypeService.updateSavingType(id, savingType);
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAuthority('SAVING_TYPE_DELETE')")
    public void deleteSavingType(@PathVariable UUID id) {
        if (savingRepository.existsBySavingType(id)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Cannot delete this saving type: one or more savings records still use it.");
        }
        savingTypeService.deleteSavingType(id);
        savingTypeRepository.deleteById(id);
    }

    @GetMapping("/{id}/history")
    @PreAuthorize("hasAuthority('SAVING_TYPE_READ') or hasAuthority('SAVING_READ')")
    public List<SavingTypeAmountHistory> getSavingTypeHistory(@PathVariable UUID id) {
        return savingTypeService.getHistory(id);
    }
}
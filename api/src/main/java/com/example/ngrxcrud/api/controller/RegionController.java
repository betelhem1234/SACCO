package com.example.ngrxcrud.api.controller;

import com.example.ngrxcrud.api.model.Region;
import com.example.ngrxcrud.api.repository.RegionRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/regions")
@CrossOrigin(origins = "*")
public class RegionController {

    @Autowired
    private RegionRepository regionRepository;

    @GetMapping
    @PreAuthorize("hasAuthority('REGION_READ') or hasAuthority('MEMBER_READ') or hasAuthority('MEMBER_CREATE')")
    public List<Region> getAllRegions() {
        return regionRepository.findAll();
    }

    @PostMapping
    @PreAuthorize("hasAuthority('REGION_CREATE')")
    public Region addRegion(@RequestBody Region region) {
        return regionRepository.save(region);
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority('REGION_UPDATE')")
    public Region updateRegion(@PathVariable UUID id, @RequestBody Region region) {
        region.setId(id);
        return regionRepository.save(region);
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAuthority('REGION_DELETE')")
    public void deleteRegion(@PathVariable UUID id) {
        regionRepository.deleteById(id);
    }
}

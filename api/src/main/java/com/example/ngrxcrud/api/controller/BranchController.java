package com.example.ngrxcrud.api.controller;

import com.example.ngrxcrud.api.model.Branch;
import com.example.ngrxcrud.api.repository.BranchRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/branches")
@CrossOrigin(origins = "*")
public class BranchController {

    @Autowired
    private BranchRepository branchRepository;

    @GetMapping
    @PreAuthorize("hasAuthority('BRANCH_READ') or hasAuthority('MEMBER_READ') or hasAuthority('MEMBER_CREATE')")
    public List<Branch> getAllBranches() {
        return branchRepository.findAll();
    }

    @PostMapping
    @PreAuthorize("hasAuthority('BRANCH_CREATE')")
    public Branch addBranch(@RequestBody Branch branch) {
        return branchRepository.save(branch);
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority('BRANCH_UPDATE')")
    public Branch updateBranch(@PathVariable UUID id, @RequestBody Branch branch) {
        branch.setId(id);
        return branchRepository.save(branch);
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAuthority('BRANCH_DELETE')")
    public void deleteBranch(@PathVariable UUID id) {
        branchRepository.deleteById(id);
    }
}

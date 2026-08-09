package dev.importflow.imports;

import dev.importflow.auth.Account;
import dev.importflow.shared.ApiException;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import java.util.UUID;

@Controller
@RequestMapping("/imports")
public class ImportWebController {
    private final JobRepository jobs;
    private final ErrorRepository errors;
    private final UploadService uploads;
    private final RetryService retries;
    public ImportWebController(JobRepository jobs, ErrorRepository errors, UploadService uploads, RetryService retries) {
        this.jobs = jobs; this.errors = errors; this.uploads = uploads; this.retries = retries;
    }
    @GetMapping
    String list(@AuthenticationPrincipal Account account, @RequestParam(defaultValue="0") int page,
            @RequestParam(defaultValue="20") int size, Model model) {
        model.addAttribute("page",jobs.findOwned(account.id(),page,size));
        return "imports/list";
    }
    @PostMapping
    String upload(@AuthenticationPrincipal Account account, @RequestParam("file") MultipartFile file, RedirectAttributes flash) {
        try { return "redirect:/imports/" + uploads.upload(account.id(),file); }
        catch (ApiException e) { flash.addFlashAttribute("error",e.getMessage()); return "redirect:/imports"; }
    }
    @GetMapping("/{id}")
    String details(@AuthenticationPrincipal Account account, @PathVariable UUID id,
            @RequestParam(defaultValue="0") int page, Model model) {
        model.addAttribute("job",jobs.findOwned(account.id(),id));
        model.addAttribute("errors",errors.findOwned(account.id(),id,page,20));
        return "imports/detail";
    }
    @PostMapping("/{id}/retry")
    String retry(@AuthenticationPrincipal Account account, @PathVariable UUID id, RedirectAttributes flash) {
        try { retries.retry(account.id(),id); flash.addFlashAttribute("notice","Retry queued from the last committed checkpoint."); }
        catch (ApiException e) {
            if (e.status() != org.springframework.http.HttpStatus.CONFLICT) { throw e; }
            flash.addFlashAttribute("error",e.getMessage());
        }
        return "redirect:/imports/"+id;
    }
}

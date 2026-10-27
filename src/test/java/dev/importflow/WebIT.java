package dev.importflow;

import dev.importflow.auth.Account;
import dev.importflow.imports.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mock.web.MockMultipartFile;
import java.nio.charset.StandardCharsets;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class WebIT extends PostgresIntegrationTest {
    @Autowired UploadService uploads;
    @Autowired JobClaims claims;
    @Autowired ImportProcessor processor;
    private Account account(String name) {
        long id = jdbc.queryForObject("INSERT INTO users(username,password_hash) VALUES (?,'hash') RETURNING id",Long.class,name);
        return new Account(id,name,"hash");
    }
    private MockMultipartFile csv() { return new MockMultipartFile("file","<script>bad</script>.csv","text/csv", "sku,name,price,stock\nA,\"<script>alert(1)</script>\",1,1\nBAD,Invalid,-1,1\n".getBytes(StandardCharsets.UTF_8)); }
    @Test void pagesRenderFormsAndEscapeUserControlledContent() throws Exception {
        var alice = account("alice");
        mvc.perform(get("/imports").with(user(alice))).andExpect(status().isOk()).andExpect(content().string(org.hamcrest.Matchers.containsString("_csrf")));
        var id = uploads.upload(alice.id(),csv()); processor.process(claims.claimNext().orElseThrow());
        String detail = mvc.perform(get("/imports/"+id).with(user(alice))).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        assertThat(detail).contains("COMPLETED","rejected records","errors.csv").doesNotContain("<script>bad");
        String products = mvc.perform(get("/products").with(user(alice))).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        assertThat(products).contains("&lt;script&gt;alert(1)&lt;/script&gt;").doesNotContain("<script>alert(1)</script>");
    }
    @Test void uploadAndRetryFormsRequireCsrfAndRespectOwnership() throws Exception {
        var alice = account("alice"); var bob = account("bob");
        mvc.perform(multipart("/imports").file(csv()).with(user(alice))).andExpect(status().isForbidden());
        var result = mvc.perform(multipart("/imports").file(csv()).with(user(alice)).with(csrf())).andExpect(status().is3xxRedirection()).andReturn();
        String location = result.getResponse().getRedirectedUrl();
        mvc.perform(get(location).with(user(bob))).andExpect(status().isNotFound());
        Claim claim = claims.claimNext().orElseThrow(); claims.fail(claim,"Transient test failure");
        mvc.perform(get(location).with(user(alice))).andExpect(status().isOk()).andExpect(content().string(org.hamcrest.Matchers.containsString("Retry from checkpoint")));
        mvc.perform(post(location+"/retry").with(user(bob)).with(csrf())).andExpect(status().isNotFound());
        mvc.perform(post(location+"/retry").with(user(alice))).andExpect(status().isForbidden());
        mvc.perform(post(location+"/retry").with(user(alice)).with(csrf())).andExpect(status().is3xxRedirection());
    }
}

package com.contactmanager.integration;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;

/** Adds contact helpers on top of {@link AbstractIntegrationTest}. */
abstract class AbstractContactIntegrationTest extends AbstractIntegrationTest {

    /** Creates a contact (one work email, one mobile number) for the user owning {@code token}; returns its id. */
    protected long createContact(String token, String first, String last, String email) throws Exception {
        String body = "{\"firstName\":\"" + first + "\",\"lastName\":\"" + last + "\",\"title\":\"Engineer\","
                + "\"emails\":[{\"label\":\"WORK\",\"address\":\"" + email + "\"}],"
                + "\"phones\":[{\"label\":\"MOBILE\",\"number\":\"+923001234567\"}]}";
        MvcResult result = mockMvc.perform(post("/api/contacts")
                        .header(HttpHeaders.AUTHORIZATION, bearer(token))
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated())
                .andReturn();
        Number id = JsonPath.read(result.getResponse().getContentAsString(), "$.id");
        return id.longValue();
    }
}

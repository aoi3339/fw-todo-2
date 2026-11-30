package com.example.todoapp;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
class ExportControllerTests {
    @Autowired MockMvc mvc;
    @MockitoBean TodoService todos;
    @MockitoBean UserMapper users;

    @Test
    void downloadsRequireLogin() throws Exception {
        for (String path : new String[] {"/export/excel", "/export/pdf"}) {
            mvc.perform(get(path)).andExpect(status().is3xxRedirection())
                    .andExpect(redirectedUrl("/login"));
        }
        verifyNoInteractions(todos);
    }

    @Test
    void bothFormatsUseExistingExportFiltersAndSendDatedAttachment() throws Exception {
        when(todos.searchForExport("課題", "資格", "desc", true)).thenReturn(List.of());
        mvc.perform(get("/export/excel").with(user("export-test"))
                .param("keyword", "課題").param("category", "資格")
                .param("order", "desc").param("showCompleted", "true"))
                .andExpect(status().isOk())
                .andExpect(content().contentType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
                .andExpect(header().string("Content-Disposition", matchesPattern("attachment; filename=\"todos_\\d{4}-\\d{2}-\\d{2}\\.xlsx\"")))
                .andExpect(header().string("Cache-Control", "no-store"));
        mvc.perform(get("/export/pdf").with(user("export-test"))
                .param("keyword", "課題").param("category", "資格")
                .param("order", "desc").param("showCompleted", "true"))
                .andExpect(status().isOk()).andExpect(content().contentType("application/pdf"))
                .andExpect(header().string("Content-Disposition", containsString(".pdf\"")));
        verify(todos, times(2)).searchForExport("課題", "資格", "desc", true);
    }

    @Test
    void downloadButtonsKeepCurrentConditionsAndStayOutOfTrash() throws Exception {
        mvc.perform(get("/todos").with(user("export-test"))
                .param("keyword", "課題").param("category", "資格")
                .param("order", "desc").param("showCompleted", "true"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Excelダウンロード")))
                .andExpect(content().string(containsString("PDFダウンロード")))
                .andExpect(content().string(containsString("/export/excel?")));
        mvc.perform(get("/todos").param("trash", "1").with(user("export-test")))
                .andExpect(status().isOk())
                .andExpect(content().string(not(containsString("PDFダウンロード"))));
    }
}

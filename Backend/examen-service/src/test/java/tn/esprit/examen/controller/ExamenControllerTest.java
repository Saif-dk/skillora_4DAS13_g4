package tn.esprit.examen.controller;

import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import tn.esprit.examen.model.Examen;
import tn.esprit.examen.service.ExamenService;
import tn.esprit.examen.service.QuestionService;

import java.util.Collections;
import java.util.List;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class ExamenControllerTest {

    @Test
    void filteredReadReturnsLocalServiceResultWithoutRemoteDependency() throws Exception {
        ExamenService examService = mock(ExamenService.class);
        QuestionService questionService = mock(QuestionService.class);
        when(examService.findByCourse("missing-course")).thenReturn(Collections.emptyList());
        MockMvc mvc = MockMvcBuilders
                .standaloneSetup(new ExamenController(examService, questionService))
                .build();

        mvc.perform(get("/api/examens").param("courseId", "missing-course"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray())
                .andExpect(jsonPath("$.length()").value(0));

        verify(examService).findByCourse("missing-course");
    }

    @Test
    void detailReadReturnsLocalExam() throws Exception {
        ExamenService examService = mock(ExamenService.class);
        QuestionService questionService = mock(QuestionService.class);
        Examen exam = Examen.builder()
                .id("exam-1")
                .titre("Java Exam")
                .courseId("course-1")
                .build();
        when(examService.findById("exam-1")).thenReturn(exam);
        MockMvc mvc = MockMvcBuilders
                .standaloneSetup(new ExamenController(examService, questionService))
                .build();

        mvc.perform(get("/api/examens/exam-1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value("exam-1"))
                .andExpect(jsonPath("$.courseId").value("course-1"));

        verify(examService).findById("exam-1");
    }
}

package com.example.stocklab.lab;

import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** 메인 화면의 결과 표. */
@RestController
@RequestMapping("/api/lab")
public class LabController {

    private final ResultBoard board;

    public LabController(ResultBoard board) {
        this.board = board;
    }

    @GetMapping("/results")
    public List<ResultBoard.Row> results() {
        return board.rows();
    }

    @DeleteMapping("/results")
    public List<ResultBoard.Row> clear() {
        board.clear();
        return board.rows();
    }
}

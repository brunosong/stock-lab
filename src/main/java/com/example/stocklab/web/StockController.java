package com.example.stocklab.web;

import com.example.stocklab.domain.SoldOutException;
import com.example.stocklab.stock.SyncTxStockService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class StockController {

    private final SyncTxStockService syncStockService;

    public StockController(SyncTxStockService syncStockService) {
        this.syncStockService = syncStockService;
    }

    @PostMapping("/products/{id}/decrease/sync")
    public void decreaseSync(@PathVariable Long id) {
        syncStockService.decrease(id);
    }

    @ExceptionHandler(SoldOutException.class)
    public ResponseEntity<String> soldOut(SoldOutException e) {
        return ResponseEntity.status(HttpStatus.CONFLICT).body(e.getMessage());
    }
}

package com.teslafin.ingestion;

import com.teslafin.domain.FilingMetadata;
import org.jsoup.Jsoup;
import org.springframework.ai.document.Document;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Strips SEC HTML filings into clean text and creates overlapping chunks with citation metadata for pgvector.
 */
@Component
public class NarrativeChunker {

    private static final int CHUNK_SIZE_CHARS = 1800;
    private static final int OVERLAP_CHARS = 250;
    private static final int MAX_CHUNKS_PER_FILING = 45;

    public List<Document> chunkFilingHtml(String html, FilingMetadata filing) {
        if (html == null || html.isBlank()) {
            return List.of();
        }
        String text = Jsoup.parse(html).text()
                .replaceAll("\\s+", " ")
                .trim();

        if (text.length() < 200) {
            return List.of();
        }

        List<Document> docs = new ArrayList<>();
        int start = 0;
        int chunkIndex = 0;
        while (start < text.length() && docs.size() < MAX_CHUNKS_PER_FILING) {
            int end = Math.min(text.length(), start + CHUNK_SIZE_CHARS);
            // Try to break cleanly on a sentence/word boundary
            if (end < text.length()) {
                int lastSpace = text.lastIndexOf(' ', end);
                if (lastSpace > start + (CHUNK_SIZE_CHARS / 2)) {
                    end = lastSpace;
                }
            }

            String slice = text.substring(start, end).trim();
            if (slice.length() >= 100) {
                Map<String, Object> metadata = Map.of(
                        "ticker", "TSLA",
                        "form_type", filing.getFormType(),
                        "fiscal_year", filing.getFiscalYear(),
                        "fiscal_period", filing.getFiscalPeriod(),
                        "accession_number", filing.getAccessionNumber(),
                        "filing_date", filing.getFilingDate().toString(),
                        "source_url", filing.getSourceUrl(),
                        "chunk_index", chunkIndex
                );
                docs.add(new Document(slice, metadata));
                chunkIndex++;
            }

            if (end >= text.length()) {
                break;
            }
            start = Math.max(end - OVERLAP_CHARS, start + 1);
        }
        return docs;
    }
}

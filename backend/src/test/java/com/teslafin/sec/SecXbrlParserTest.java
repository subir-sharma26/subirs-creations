package com.teslafin.sec;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.teslafin.domain.CalculationType;
import com.teslafin.domain.MetricCode;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class SecXbrlParserTest {

    private final ObjectMapper objectMapper = new ObjectMapper();
    private final SecXbrlParser parser = new SecXbrlParser();

    @Test
    void parseAnnualMetrics_extractsReportedAndDerivedEbitdaAndFcf() throws Exception {
        String sampleCompanyFacts = """
                {
                  "facts": {
                    "us-gaap": {
                      "RevenueFromContractWithCustomerExcludingAssessedTax": {
                        "units": {
                          "USD": [
                            { "form": "10-K", "start": "2023-01-01", "end": "2023-12-31", "filed": "2024-01-29", "val": 96773000000, "accn": "0001" },
                            { "form": "10-K", "start": "2024-01-01", "end": "2024-12-31", "filed": "2025-01-30", "val": 97690000000, "accn": "0002" },
                            { "form": "10-Q", "start": "2024-01-01", "end": "2024-03-31", "filed": "2024-04-24", "val": 21301000000, "accn": "0003" }
                          ]
                        }
                      },
                      "OperatingIncomeLoss": {
                        "units": {
                          "USD": [
                            { "form": "10-K", "start": "2024-01-01", "end": "2024-12-31", "filed": "2025-01-30", "val": 7076000000, "accn": "0002" }
                          ]
                        }
                      },
                      "DepreciationDepletionAndAmortization": {
                        "units": {
                          "USD": [
                            { "form": "10-K", "start": "2024-01-01", "end": "2024-12-31", "filed": "2025-01-30", "val": 5368000000, "accn": "0002" }
                          ]
                        }
                      },
                      "NetCashProvidedByUsedInOperatingActivities": {
                        "units": {
                          "USD": [
                            { "form": "10-K", "start": "2024-01-01", "end": "2024-12-31", "filed": "2025-01-30", "val": 14923000000, "accn": "0002" }
                          ]
                        }
                      },
                      "PaymentsToAcquirePropertyPlantAndEquipment": {
                        "units": {
                          "USD": [
                            { "form": "10-K", "start": "2024-01-01", "end": "2024-12-31", "filed": "2025-01-30", "val": 11342000000, "accn": "0002" }
                          ]
                        }
                      }
                    }
                  }
                }
                """;

        JsonNode root = objectMapper.readTree(sampleCompanyFacts);
        List<SecXbrlParser.ParsedMetricFact> facts = parser.parseAnnualMetrics(root);

        var ebitda2024 = facts.stream()
                .filter(f -> f.fiscalYear() == 2024 && f.metricCode() == MetricCode.EBITDA)
                .findFirst()
                .orElseThrow();

        assertThat(ebitda2024.valueAmount()).isEqualByComparingTo("12444000000");
        assertThat(ebitda2024.calculationType()).isEqualTo(CalculationType.DERIVED_FROM_SEC_XBRL);

        var fcf2024 = facts.stream()
                .filter(f -> f.fiscalYear() == 2024 && f.metricCode() == MetricCode.FREE_CASH_FLOW)
                .findFirst()
                .orElseThrow();
        assertThat(fcf2024.valueAmount()).isEqualByComparingTo("3581000000");
    }
}

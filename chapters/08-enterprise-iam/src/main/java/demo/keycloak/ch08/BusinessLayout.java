package demo.keycloak.ch08;

import tools.jackson.databind.json.JsonMapper;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.format.DateTimeParseException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

record BusinessLayout(
        String titleLabel, String amountLabel, String example, String kind, List<Field> fields) {
    record Field(String key, String label, String type, List<String> options) {
        boolean valid(String value) {
            if (value == null || value.isBlank() || value.length() > 120) {
                return false;
            }
            try {
                return switch (type) {
                    case "choice" -> options.contains(value);
                    case "integer" -> value.matches("[0-9]{1,9}");
                    case "percent" -> value.matches("[0-9]{1,3}") && Integer.parseInt(value) <= 100;
                    case "date" -> LocalDate.parse(value).toString().equals(value);
                    case "datetime-local" -> LocalDateTime.parse(value).toString().equals(value);
                    case "month" -> YearMonth.parse(value).toString().equals(value);
                    case "text" -> true;
                    default -> false;
                };
            } catch (DateTimeParseException e) {
                return false;
            }
        }
    }

    static BusinessLayout load(DocumentMapper db, JsonMapper json, String code) {
        return db.layout(code)
                .map(
                        row ->
                                new BusinessLayout(
                                        row.titleLabel(),
                                        row.amountLabel(),
                                        row.example(),
                                        row.kind(),
                                        List.of(json.readValue(row.fields(), Field[].class))))
                .orElse(new BusinessLayout("名称", "金额", "", "workflow", List.of()));
    }

    boolean workflow() {
        return kind.equals("workflow");
    }

    boolean supports(String action) {
        return switch (action) {
            case "read", "export" -> true;
            case "approve", "reject" -> workflow();
            case "create", "import", "update", "delete" -> !kind.equals("report");
            default -> false;
        };
    }

    Map<String, String> validate(Map<String, String> input) {
        Map<String, String> values = input == null ? Map.of() : input;
        var result = new LinkedHashMap<String, String>();
        for (var field : fields) {
            String value = values.get(field.key());
            if (!field.valid(value)) {
                throw invalid("请核对「" + field.label() + "」。");
            }
            result.put(field.key(), value.strip());
        }
        if (values.size() != result.size()) {
            throw invalid("包含当前业务不支持的字段。");
        }
        checkRange(result, "start", "end");
        checkRange(result, "fromTime", "toTime");
        checkRange(result, "visitTime", "leaveTime");
        checkRange(result, "signed", "due");
        checkRange(result, "apply", "repay");
        checkRange(result, "date", "returnDate");
        if (result.containsKey("origin")
                && result.get("origin").equals(result.get("destination"))) {
            throw invalid("调出仓与调入仓不能相同。");
        }
        if (result.containsKey("checks")
                && result.containsKey("defects")
                && Integer.parseInt(result.get("defects"))
                        > Integer.parseInt(result.get("checks"))) {
            throw invalid("不合格数不能超过抽检数。");
        }
        if (result.containsKey("qty") && Integer.parseInt(result.get("qty")) == 0) {
            throw invalid("数量必须大于零。");
        }
        return result;
    }

    private static void checkRange(Map<String, String> values, String from, String to) {
        if (values.containsKey(from)
                && values.containsKey(to)
                && values.get(from).compareTo(values.get(to)) > 0) {
            throw invalid("结束日期或时间不能早于开始日期或时间。");
        }
    }

    private static BusinessException invalid(String message) {
        return new BusinessException(BusinessException.Kind.INVALID, message);
    }
}

package com.ericsson.leaving.api.services.listeners;

import java.lang.reflect.Field;
import java.lang.reflect.ParameterizedType;
import java.lang.reflect.Type;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.apache.fesod.sheet.annotation.ExcelProperty;
import org.apache.fesod.sheet.context.AnalysisContext;
import org.apache.fesod.sheet.exception.ExcelDataConvertException;
import org.apache.fesod.sheet.metadata.data.ReadCellData;
import org.apache.fesod.sheet.read.listener.ReadListener;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.validation.BeanPropertyBindingResult;
import org.springframework.validation.Errors;
import org.springframework.validation.FieldError;
import org.springframework.validation.Validator;

import com.ericsson.leaving.api.models.RowError;

public abstract class BaseImportListener<T> implements ReadListener<T> {
    protected final Logger logger = LoggerFactory.getLogger(BaseImportListener.class);

    private int headerRowCount = 1;

    private final Map<Integer, RowError> rowErrorMap = new HashMap<>();
    private final Map<Integer, String> columnMap = new HashMap<>();
    private final Validator validator;
    private final Class<?> rowType;

    public BaseImportListener(Validator validator) {
        this.validator = validator;
        Type superclass = getClass().getGenericSuperclass();
        if (superclass instanceof ParameterizedType parameterizedType
            && parameterizedType.getActualTypeArguments()[0] instanceof Class<?> concreteType) {
            this.rowType = concreteType;
        } else {
            this.rowType = null;
        }
    }

    @Override
    public void invoke(T excelRow, AnalysisContext context) {
        Integer rowIndex = context.readRowHolder().getRowIndex() + headerRowCount - 1;
        RowError rowError = getRowError(rowIndex);

        Errors errors = new BeanPropertyBindingResult(excelRow, "excelRow");
        validator.validate(excelRow, errors);
        if (errors.hasErrors()) {
            errors.getFieldErrors().forEach(fieldError -> addError(rowError, fieldError));
        }

        parseDataRow(excelRow, rowError);
    }

    protected abstract void parseDataRow(T excelRow, RowError rowError);

    private void addError(RowError row, FieldError fieldError) {
        String fieldName = fieldError.getField();
        if (rowType != null) {
            try {
                Field field = rowType.getDeclaredField(fieldError.getField());
                ExcelProperty annotation = field.getAnnotation(ExcelProperty.class);
                if (annotation != null && annotation.value().length > 0) {
                    fieldName = annotation.value()[0];
                }
            } catch (Exception ex) {
                logger.warn(ex.getMessage(), ex);
            }
        }
        row.addValueError(fieldName, fieldError.getDefaultMessage());
    }

    @Override
    public void doAfterAllAnalysed(AnalysisContext context) {
        // no-op
    }

    @Override
    public void invokeHead(Map<Integer, ReadCellData<?>> headMap, AnalysisContext context) {
        headMap.forEach((key, value) -> columnMap.put(key, value.getStringValue()));
        context.currentReadHolder().globalConfiguration().setAutoTrim(true);
        int rowIndex = context.readRowHolder().getRowIndex() + 1;
        if (rowIndex > headerRowCount) {
            headerRowCount = rowIndex;
        }
    }

    @Override
    public void onException(Exception exception, AnalysisContext context) throws Exception {
        if (exception instanceof ExcelDataConvertException dataConvertEx) {
            Integer rowIndex = context.readRowHolder().getRowIndex() + headerRowCount - 1;
            Integer columnIndex = dataConvertEx.getColumnIndex();
            String fieldName = columnMap.get(columnIndex);
            addError(rowIndex, fieldName, "value convert failed");
            logger.warn("row {} column {} exception occurred, data is: {}", rowIndex,
                        columnIndex, dataConvertEx.getCellData().getStringValue());
        } else {
            logger.warn("parsing excel data failed:{}", exception.getMessage());
            Integer rowIndex = context.readRowHolder().getRowIndex();
            addError(rowIndex, "parsing excel data failed", exception.getMessage());
        }
    }

    public boolean hasError() {
        return !rowErrorMap.isEmpty() && rowErrorMap.values().stream().anyMatch(RowError::hasError);
    }

    public List<RowError> getErrors() {
        return rowErrorMap.values().stream()
            .filter(RowError::hasError)
            .toList();
    }

    protected RowError getRowError(Integer rowIndex) {
        return rowErrorMap.computeIfAbsent(rowIndex, RowError::new);
    }

    private void addError(Integer rowIndex, String fieldName, String message) {
        rowErrorMap.computeIfAbsent(rowIndex, RowError::new)
            .addValueError(new RowError.ValueError(fieldName, message));
    }
}

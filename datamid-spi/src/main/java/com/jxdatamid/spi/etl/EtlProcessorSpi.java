package com.jxdatamid.spi.etl;

import com.jxdatamid.spi.model.DataRecord;
import com.jxdatamid.spi.model.ProcessOutcome;

import java.util.List;
import java.util.Map;

/**
 * Chunked streaming ETL processor (validation, filtering, transformation).
 */
public interface EtlProcessorSpi {

    String processorId();

    List<ProcessOutcome> processChunk(List<DataRecord> chunk, Map<String, Object> options);
}

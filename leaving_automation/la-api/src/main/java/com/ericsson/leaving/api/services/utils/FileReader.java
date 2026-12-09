package com.ericsson.leaving.api.services.utils;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.*;
import java.util.ArrayList;
import java.util.List;

public class FileReader {
    private static final Logger logger = LoggerFactory.getLogger(FileReader.class);
    public static List<String> ReadFileAsList(String path) {
        List<String> list = new ArrayList<>();
        String line = "";
        File filename = new File(path);
        try {
            InputStreamReader reader = new InputStreamReader(
                    new FileInputStream(filename));
            try (BufferedReader br = new BufferedReader(reader)) {
                line = br.readLine();
                while (line != null) {
                    list.add(line);
                    line = br.readLine();
                }
            }
        } catch (IOException e) {
            logger.error("Could not read the file from {}", path);
        }

        return list;
    }
}

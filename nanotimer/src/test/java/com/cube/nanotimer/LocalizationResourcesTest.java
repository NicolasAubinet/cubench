package com.cube.nanotimer;

import org.junit.Assert;
import org.junit.Test;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Keeps the Simplified Chinese resources in step with the default strings. */
public class LocalizationResourcesTest {

  private static final String[] RES_DIRS = {"src/main/res", "../datamodel/src/main/res"};
  private static final Pattern ENTRY = Pattern.compile(
      "<(string|string-array|plurals)\\b([^>]*)>([\\s\\S]*?)</\\1>");
  private static final Pattern ITEM = Pattern.compile(
      "<item\\b[^>]*>([\\s\\S]*?)</item>");
  private static final Pattern PLACEHOLDER = Pattern.compile(
      "%(?:\\d+\\$)?(?:[-+#0,(]*\\d*(?:\\.\\d+)?[a-zA-Z]|%)");
  private static final Pattern TAG = Pattern.compile("</?[a-zA-Z][^>]*>");

  @Test
  public void simplifiedChineseHasEveryEntryAndKeepsItsFormatting() throws IOException {
    for (String dir : RES_DIRS) {
      Map<String, String> base = entries(new File(dir, "values/strings.xml"));
      Map<String, String> zh = entries(new File(dir, "values-zh-rCN/strings.xml"));
      Assert.assertEquals(dir + " keys", base.keySet(), zh.keySet());
      for (Map.Entry<String, String> entry : base.entrySet()) {
        String key = entry.getKey();
        String translated = zh.get(key);
        Assert.assertEquals(dir + " " + key + " placeholders",
            placeholders(entry.getValue()), placeholders(translated));
        Assert.assertEquals(dir + " " + key + " markup",
            tags(entry.getValue()), tags(translated));
      }
    }
  }

  private static Map<String, String> entries(File file) throws IOException {
    String xml = new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8)
        .replaceAll("<!--[\\s\\S]*?-->", "");
    Map<String, String> entries = new LinkedHashMap<>();
    Matcher entry = ENTRY.matcher(xml);
    while (entry.find()) {
      String attributes = entry.group(2);
      if (attributes.contains("translatable=\"false\"")) {
        continue;
      }
      Matcher name = Pattern.compile("name=\"([^\"]+)\"").matcher(attributes);
      Assert.assertTrue("Unnamed " + entry.group(1) + " in " + file, name.find());
      String text = "plurals".equals(entry.group(1))
          ? pluralOther(entry.group(3)) : entry.group(3);
      entries.put(name.group(1), text);
    }
    Assert.assertFalse("No entries in " + file, entries.isEmpty());
    return entries;
  }

  private static String pluralOther(String body) {
    Matcher item = ITEM.matcher(body);
    while (item.find()) {
      Matcher opening = Pattern.compile("<item\\b([^>]*)>").matcher(body);
      if (opening.find(item.start()) && opening.group(1).contains("quantity=\"other\"")) {
        return item.group(1);
      }
    }
    throw new AssertionError("No other plural form");
  }

  private static List<String> placeholders(String text) {
    return matches(PLACEHOLDER, text);
  }

  private static List<String> tags(String text) {
    return matches(TAG, text);
  }

  private static List<String> matches(Pattern pattern, String text) {
    List<String> values = new ArrayList<>();
    Matcher matcher = pattern.matcher(text);
    while (matcher.find()) {
      values.add(matcher.group());
    }
    Collections.sort(values);
    return values;
  }
}

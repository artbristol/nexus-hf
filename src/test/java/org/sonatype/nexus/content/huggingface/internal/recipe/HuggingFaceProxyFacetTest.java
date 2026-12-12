/*
 * Hugging Face proxy format for Nexus Repository Core.
 *
 * This program and the accompanying materials are made available under the terms of the Eclipse Public License Version 1.0,
 * which accompanies this distribution and is available at http://www.eclipse.org/legal/epl-v10.html.
 */
package org.sonatype.nexus.content.huggingface.internal.recipe;

import java.net.URI;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class HuggingFaceProxyFacetTest
{
  private final ObjectMapper objectMapper = new ObjectMapper();

  @Test
  public void stripsXetHashesAtAnyDepth() throws Exception {
    JsonNode node = objectMapper.readTree("""
        [{"type":"file","path":"model.safetensors","xetHash":"abc","lfs":{"oid":"x","xetHash":"def"}},
         {"type":"directory","path":"onnx"}]""");
    assertTrue(HuggingFaceProxyFacet.stripXetHashes(node));
    assertEquals(objectMapper.readTree("""
        [{"type":"file","path":"model.safetensors","lfs":{"oid":"x"}},
         {"type":"directory","path":"onnx"}]"""), node);
    assertFalse(HuggingFaceProxyFacet.stripXetHashes(node));
  }

  @Test
  public void normalizesEtags() {
    assertEquals("10c66461e4c109db5a2196bff4bb59be30396ed8",
        HuggingFaceProxyFacet.normalizeEtag("\"10c66461e4c109db5a2196bff4bb59be30396ed8\""));
    assertEquals("1389-8N8", HuggingFaceProxyFacet.normalizeEtag("W/\"1389-8N8\""));
    assertEquals("abc", HuggingFaceProxyFacet.normalizeEtag("abc"));
    assertNull(HuggingFaceProxyFacet.normalizeEtag(null));
  }

  @Test
  public void encodesInvalidQueryCharactersWithoutDroppingValidEscapes() throws Exception {
    assertEquals("search=gpt%202&limit=1", HuggingFaceProxyFacet.encodeQuery("search=gpt%202&limit=1"));
    assertEquals("search=a%7Cb&filter=%7Bx%7D%5By%5D",
        HuggingFaceProxyFacet.encodeQuery("search=a|b&filter={x}[y]"));
    assertEquals("q=100%25%20ok%20%C3%A9", HuggingFaceProxyFacet.encodeQuery("q=100%%20ok é"));
    for (String q : new String[]{
        "search=a|b", "filter={x}[y]^`", "q=100%", "search=café", "a=1&b=2/3?4:5@6"}) {
      URI uri = new URI("https://huggingface.co/api/models?" + HuggingFaceProxyFacet.encodeQuery(q));
      assertTrue(uri.getRawQuery() != null && !uri.getRawQuery().isEmpty());
    }
  }
}

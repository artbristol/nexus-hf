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
  public void rejectsNegativeAndInvalidSizes() {
    assertEquals(Long.valueOf(0L), HuggingFaceProxyFacet.parseSize("0"));
    assertEquals(Long.valueOf(1024L), HuggingFaceProxyFacet.parseSize("1024"));
    assertNull(HuggingFaceProxyFacet.parseSize("-1"));
    assertNull(HuggingFaceProxyFacet.parseSize("-5"));
    assertNull(HuggingFaceProxyFacet.parseSize("abc"));
    assertNull(HuggingFaceProxyFacet.parseSize(null));
  }

  @Test
  public void comparesOriginsBySchemeHostAndEffectivePort() {
    URI hub = URI.create("https://huggingface.co/");
    assertTrue(HuggingFaceProxyFacet.isSameOrigin(URI.create("HTTPS://HuggingFace.CO:443/org/model"), hub));
    assertFalse(HuggingFaceProxyFacet.isSameOrigin(URI.create("http://huggingface.co/org/model"), hub));
    assertFalse(HuggingFaceProxyFacet.isSameOrigin(URI.create("https://huggingface.co:8443/org/model"), hub));
    assertFalse(HuggingFaceProxyFacet.isSameOrigin(URI.create("https://cdn.huggingface.co/org/model"), hub));
    assertFalse(HuggingFaceProxyFacet.isSameOrigin(URI.create("/relative/path"), hub));
  }
}

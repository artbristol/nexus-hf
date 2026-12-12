/*
 * Hugging Face proxy format for Nexus Repository Core.
 *
 * This program and the accompanying materials are made available under the terms of the Eclipse Public License Version 1.0,
 * which accompanies this distribution and is available at http://www.eclipse.org/legal/epl-v10.html.
 */
package org.sonatype.nexus.content.huggingface.internal.recipe;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.atomic.AtomicBoolean;

import org.sonatype.nexus.repository.huggingface.HuggingFaceFileInfo;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.apache.http.HttpResponse;
import org.apache.http.client.methods.HttpGet;
import org.apache.http.entity.BasicHttpEntity;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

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
  public void cleansUpTempFileAndHttpResourcesWhenExecutorRejectsDownload() throws Exception {
    Path temp = Files.createTempFile("huggingface-rejected-", ".part");
    StreamingDownload download = new StreamingDownload(
        temp, new HuggingFaceFileInfo("607a30d783dfa663caf39e06633721c8d4cfcd7e", null, 10L), null);
    HttpGet request = new HttpGet("https://huggingface.co/a/b/resolve/main/x");
    AtomicBoolean streamClosed = new AtomicBoolean();
    BasicHttpEntity entity = new BasicHttpEntity();
    entity.setContent(new ByteArrayInputStream(new byte[0]) {
      @Override
      public void close() {
        streamClosed.set(true);
      }
    });
    HttpResponse response = mock(HttpResponse.class);
    when(response.getEntity()).thenReturn(entity);
    ExecutorService executor = Executors.newSingleThreadExecutor();
    executor.shutdownNow();

    assertThrows(RejectedExecutionException.class,
        () -> HuggingFaceProxyFacet.submitDownload(executor, download, request, response, () -> {}));
    assertFalse(Files.exists(temp));
    assertTrue(request.isAborted());
    assertTrue(streamClosed.get());
  }
}

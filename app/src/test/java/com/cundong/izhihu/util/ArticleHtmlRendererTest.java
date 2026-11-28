package com.cundong.izhihu.util;

import org.junit.Test;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;

import java.util.Arrays;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class ArticleHtmlRendererTest {

    @Test public void removesOriginalAndDiscussionPromptsForEveryAnswer() {
        String firstAnswer = "<div class='answer'><div class='meta'><span class='author'>甲</span>"
                + "<a class='originUrl' href='https://www.zhihu.com/answer/1' hidden>查看知乎原文</a></div>"
                + "<div class='content'>第一段<a href='https://www.zhihu.com/answer/1'>研究资料</a>"
                + "<div class='view-more'><a href='https://example.org/appendix'>附录</a></div></div></div>";
        String nextAnswer = "<div class='answer'><div class='meta'><span class='author'>乙</span>"
                + "<a class='originUrl' href='//www.zhihu.com/answer/2'>原文</a></div>"
                + "<div class='content'>第二段</div></div>";
        String discussion = "<div class='view-more'><a href='https://www.zhihu.com/question/1'>"
                + "查看知乎讨论<span class='js-question-holder'></span></a></div>";
        Document doc = Jsoup.parseBodyFragment(ArticleHtmlRenderer.render(
                "<div class='question'>" + firstAnswer + nextAnswer + discussion + "</div>"
                + "<div class='question'>" + nextAnswer + discussion + "</div>").getBodyHtml());

        assertTrue(doc.select(".meta .originUrl, .question > .view-more").isEmpty());
        assertEquals(Arrays.asList("甲", "乙", "乙"), doc.select(".author").eachText());
        assertEquals(Arrays.asList("研究资料", "附录"), doc.select("a").eachText());
        assertEquals(3, doc.select(".content").size());
    }

    @Test public void recognizesUnmarkedZhihuPromptsAndPreservesInlineCitations() {
        Document doc = Jsoup.parseBodyFragment(ArticleHtmlRenderer.render(
                "<p><a href='https://www.zhihu.com/question/9'>进入「知乎」查看相关讨论</a></p>"
                + "<p><a href='zhihu://answers/8'>查看知乎原文</a></p>"
                + "<p>普通引用：<a href='https://www.zhihu.com/question/9'>知乎上的相关讨论</a></p>"
                + "<p><a href='https://example.org/annotation'>查看知乎原文</a></p>"
                + "<p>作者说：进入「知乎」查看原文。</p>").getBodyHtml());

        assertEquals(Arrays.asList("知乎上的相关讨论", "查看知乎原文"), doc.select("a").eachText());
        assertTrue(doc.text().contains("作者说：进入「知乎」查看原文。"));
    }

    @Test public void sanitizesExecutableArticleMarkup() {
        ArticleHtmlRenderer.RenderedArticle result = ArticleHtmlRenderer.render(
                "<h2>安全阅读</h2>"
                        + "<script>alert(1)</script>"
                        + "<p onclick='steal()'>正文</p>"
                        + "<a href='java&#x0A;script:alert(2)'>危险链接</a>"
                        + "<img src='https://example.com/a.jpg' onerror='steal()'>");

        assertFalse(result.getBodyHtml().contains("<script"));
        assertFalse(result.getBodyHtml().contains("onclick"));
        assertFalse(result.getBodyHtml().contains("onerror"));
        assertFalse(result.getBodyHtml().toLowerCase().contains("javascript:"));
        assertTrue(result.getBodyHtml().contains("https://example.com/a.jpg"));
    }

    @Test public void exposesStableSectionsForArticleTableOfContents() {
        ArticleHtmlRenderer.RenderedArticle result = ArticleHtmlRenderer.render(
                "<h2>第一章</h2><p>甲</p>"
                        + "<div class='question-title'>第二章</div><p>乙</p>"
                        + "<h3>第三章</h3>");

        assertEquals(3, result.getSections().size());
        assertEquals("第一章", result.getSections().get(0).getTitle());
        assertEquals("reader-section-1", result.getSections().get(0).getId());
        assertTrue(result.getBodyHtml().contains("id=\"reader-section-1\""));
        assertTrue(result.getBodyHtml().contains("id=\"reader-section-2\""));
        assertTrue(result.getBodyHtml().contains("id=\"reader-section-3\""));
    }

    @Test public void clampsSystemFontScaleToReadableWebViewRange() {
        assertEquals(100, ArticleHtmlRenderer.textZoomForFontScale(0.85f));
        assertEquals(130, ArticleHtmlRenderer.textZoomForFontScale(1.30f));
        assertEquals(200, ArticleHtmlRenderer.textZoomForFontScale(2.40f));
    }

    @Test public void removesEmbeddedDocumentsAndDangerousInlineStyles() {
        ArticleHtmlRenderer.RenderedArticle result = ArticleHtmlRenderer.render(
                "<iframe src='https://example.com'></iframe>"
                        + "<object data='https://example.com/a'></object>"
                        + "<p style='background:url(javascript:alert(1))'>正文</p>");

        assertFalse(result.getBodyHtml().contains("iframe"));
        assertFalse(result.getBodyHtml().contains("object"));
        assertFalse(result.getBodyHtml().contains("style="));
    }

    @Test public void removesUnsafeLocalAndIntentUrls() {
        ArticleHtmlRenderer.RenderedArticle result = ArticleHtmlRenderer.render(
                "<a href='intent://open'>intent</a>"
                        + "<img src='file:///private/data'>"
                        + "<a href='https://example.com/read'>safe</a>");

        assertFalse(result.getBodyHtml().contains("intent://"));
        assertFalse(result.getBodyHtml().contains("file:///"));
        assertTrue(result.getBodyHtml().contains("https://example.com/read"));
    }
}

package com.cundong.izhihu.util;

import android.content.Context;

import androidx.preference.PreferenceManager;

import com.cundong.izhihu.Constants;
import com.cundong.izhihu.R;
import com.cundong.izhihu.entity.NewsDetailEntity;
import com.cundong.izhihu.http.NewsApiClient.Payload;

import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/** Prepares validated article content on a worker before handing it to the WebView. */
public final class ReaderPage {
	public static final String ASSET_BASE = "https://appassets.androidplatform.net/assets/www/";
	public final Payload<NewsDetailEntity> source;
	public final String html;
	public final List<ArticleHtmlRenderer.Section> sections;
	public final String[] imageUrls;

	private ReaderPage(Payload<NewsDetailEntity> source, String html, List<ArticleHtmlRenderer.Section> sections, Set<String> images) {
		this.source = source;
		this.html = html;
		this.sections = sections;
		this.imageUrls = images.toArray(new String[0]);
	}

	public static ReaderPage prepare(Context context, Payload<NewsDetailEntity> source) {
		NewsDetailEntity detail = source.entity;
		Document doc = Jsoup.parseBodyFragment(detail.body);
		List<ArticleHtmlRenderer.Section> sections = ArticleHtmlRenderer.prepareBody(doc);
		Element hero = doc.selectFirst(".img-place-holder");
		if (hero == null) {
			Element container = doc.selectFirst(".main-wrap");
			hero = (container == null ? doc.body() : container).prependElement("div");
		}
		hero.attr("class", "img-wrap");
		if (detail.image_hue != null && detail.image_hue.matches("0x[0-9a-fA-F]{6}")) {
			hero.attr("style", "--hero-color:#" + detail.image_hue.substring(2));
		}
		String headerImage = NewsUrlUtils.isHttpUrl(detail.image)
				? detail.image : ASSET_BASE + "news_detail_header_def_v3.jpg";
		hero.appendElement("img").addClass("detail-hero").attr("src", headerImage).attr("alt", "");
		hero.appendElement("div").addClass("img-mask");
		hero.appendElement("h1").addClass("headline-title").text(detail.title);
		if (detail.image_source != null && !detail.image_source.isEmpty()) {
			hero.appendElement("span").addClass("img-source").text(detail.image_source);
		}

		for (Element meta : doc.select(".answer .meta")) {
			Element author = meta.selectFirst(".author");
			if (author != null) {
				String name = author.text().replaceFirst("[，,]\\s*$", "");
				author.text(context.getString(R.string.reader_byline, name));
				meta.select(".avatar, .bio").remove();
			}
		}

		Set<String> images = new LinkedHashSet<>();
		for (Element image : doc.select("img[src]")) {
			String url = image.attr("src");
			if (url.startsWith(ASSET_BASE)) {
				continue;
			}
			// Validate legacy protocol-relative CDN URLs while preserving their existing cache keys.
			String webUrl = url.trim();
			if (webUrl.startsWith("//")) webUrl = "https:" + webUrl;
			if (!NewsUrlUtils.isHttpUrl(webUrl)) {
				image.removeAttr("src");
				continue;
			}
			images.add(url);
			String asset = ZhihuUtils.getCacheImgAssetUrl(url);
			image.attr("ori_link", url).attr("src_link", asset).attr("src", asset + "?cached");
			image.attr("onerror", "this.style.opacity=0").attr("onload", "this.style.opacity=1");
			if (!image.hasClass("detail-hero") && !image.hasClass("avatar")) {
				String fileName = asset.substring(asset.lastIndexOf('/') + 1);
				image.attr("onclick", "openImage('" + fileName + "'); return false;");
			}
		}

		android.content.SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(context);
		String classes = prefs.getBoolean("dark_theme?", false) ? "night" : "";
		if (prefs.getBoolean("reader_large_text", false)) {
			classes += " large-text";
		}
		String template = AssetsUtils.loadText(context, Constants.TEMPLATE_DEF_URL);
		if (template == null) {
			throw new IllegalStateException("Missing article template");
		}
		return new ReaderPage(source, template.replace("{readerClasses}", classes)
				.replace("{content}", doc.body().html()), sections, images);
	}
}

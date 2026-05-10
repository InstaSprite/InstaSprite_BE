package org.olaz.instasprite_be.feed.service;

import java.util.List;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import lombok.RequiredArgsConstructor;

import org.olaz.instasprite_be.feed.entity.Post;
import org.olaz.instasprite_be.feed.entity.PostImage;
import org.olaz.instasprite_be.feed.repository.PostImageRepository;
import org.olaz.instasprite_be.global.vo.Image;
import org.olaz.instasprite_be.global.vo.ImageType;
import org.olaz.instasprite_be.infra.storage.ImageUploader;

@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
public class PostImageService {

	private final ImageUploader uploader;
	private final PostImageRepository postImageRepository;

	@Transactional
	public void deleteAll(Post post) {
		final List<PostImage> postImages = postImageRepository.findAllByPost(post);
		postImages.forEach(pi -> uploader.deleteImage(pi.getImage(), "post"));
		postImageRepository.deleteAll(postImages);
	}

	@Transactional
	public void saveAll(Post post, List<MultipartFile> multipartFiles, List<String> altTexts) {
		final List<Image> images = multipartFiles.stream()
			.map(pi -> uploader.uploadImage(pi, "post"))
			.collect(Collectors.toList());

		postImageRepository.savePostImages(images, post.getId(), altTexts);
		for (int i = 0; i < images.size(); i++) {
			post.getPostImages().add(new PostImage(post, images.get(i), altTexts.get(i)));
		}
	}

	@Transactional
	public void saveAllFromKeys(Post post, List<String> keys, List<String> contentTypes, List<Integer> widths, List<Integer> heights, List<String> dominantColors, List<String> altTexts) {
		for (int i = 0; i < keys.size(); i++) {
			String key = keys.get(i);
			String ct = contentTypes.get(i);
			Integer width = (widths != null && i < widths.size() && widths.get(i) != null) ? widths.get(i) : 1080;
			Integer height = (heights != null && i < heights.size() && heights.get(i) != null) ? heights.get(i) : 1080;
			String domColor = (dominantColors != null && i < dominantColors.size()) ? dominantColors.get(i) : null;
			String altText = (altTexts != null && i < altTexts.size()) ? altTexts.get(i) : null;

			String extension = ct.substring(ct.indexOf('/') + 1).toUpperCase();
			if ("JPG".equals(extension)) {
				extension = "JPEG";
			}

			Image image = Image.builder()
				.imageUrl(key)
				.imageType(ImageType.valueOf(extension))
				.imageName("post_" + i)
				.imageUUID(key)
				.imageWidth(width)
				.imageHeight(height)
				.dominantColor(domColor)
				.build();

			PostImage postImage = PostImage.builder()
				.post(post)
				.image(image)
				.altText(altText)
				.build();

			postImageRepository.save(postImage);
			post.getPostImages().add(postImage);
		}
	}
}

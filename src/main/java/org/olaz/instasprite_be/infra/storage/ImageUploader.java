package org.olaz.instasprite_be.infra.storage;


import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import org.olaz.instasprite_be.global.error.exception.FileConvertFailException;
import org.olaz.instasprite_be.global.util.ImageUtil;
import org.olaz.instasprite_be.global.vo.Image;

@Slf4j
@RequiredArgsConstructor
@Component
public class ImageUploader {

    private final StorageService storageService;

	public Image uploadImage(MultipartFile multipartFile, String dirName) {
		final Image image = ImageUtil.convertMultipartToImage(multipartFile);
		final String filename = convertToFilename(dirName, image);
		final String url = storageService.upload(multipartFile, filename);
		image.setUrl(url);
		return image;
	}

	public void deleteImage(Image image, String dirName) {
		if (image.getImageUUID().equals("base-UUID")) {
			return;
		}
		final String filename = convertToFilename(dirName, image);
		storageService.delete(filename);
	}

	private String convertToFilename(String dirName, Image image) {
		return dirName + "/" + image.getImageUUID() + "_" + image.getImageName() + "." + image.getImageType();
	}

}



package br.com.utfpr.gerenciamento.server.controller;

import br.com.utfpr.gerenciamento.server.model.Item;
import br.com.utfpr.gerenciamento.server.model.ItemImage;
import br.com.utfpr.gerenciamento.server.service.CrudService;
import br.com.utfpr.gerenciamento.server.service.ItemService;
import br.com.utfpr.gerenciamento.server.storage.ImageTypes;
import br.com.utfpr.gerenciamento.server.storage.StorageObjectNotFoundException;
import br.com.utfpr.gerenciamento.server.storage.StorageService;
import br.com.utfpr.gerenciamento.server.storage.StoredObject;
import org.springframework.core.io.InputStreamResource;
import org.springframework.data.domain.Page;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartHttpServletRequest;

import jakarta.servlet.http.HttpServletRequest;
import java.util.List;
import java.util.concurrent.TimeUnit;

@RestController
@RequestMapping("item")
public class ItemController extends CrudController<Item, Long> {

    private final ItemService itemService;
    private final StorageService storageService;
    private List<ItemImage> imagesToCopy;

    public ItemController(ItemService itemService, StorageService storageService) {
        this.itemService = itemService;
        this.storageService = storageService;
    }

    /**
     * Imagem de um item, lida do bucket privado pela API. Exige usuário autenticado
     * (GET /item/** cai em anyRequest().authenticated()).
     */
    @GetMapping("/image")
    public ResponseEntity<InputStreamResource> getImage(@RequestParam("name") String name) {
        if (!ImageTypes.isValidObjectName(name)) {
            return ResponseEntity.badRequest().build();
        }
        StoredObject object = storageService.get(name);
        ResponseEntity.BodyBuilder response = ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(ImageTypes.safeResponseType(object.contentType())))
                .cacheControl(CacheControl.maxAge(1, TimeUnit.HOURS).cachePrivate())
                .header("X-Content-Type-Options", "nosniff")
                .header("Content-Security-Policy", "default-src 'none'; sandbox");
        if (object.size() >= 0) {
            response.contentLength(object.size());
        }
        return response.body(new InputStreamResource(object.content()));
    }

    @ExceptionHandler(StorageObjectNotFoundException.class)
    public ResponseEntity<Void> imageNotFound() {
        return ResponseEntity.status(HttpStatus.NOT_FOUND).build();
    }

    @Override
    protected CrudService<Item, Long> getService() {
        return itemService;
    }

    @Override
    public void preSave(Item object) {
        if (object.getId() == null && object.getImageItem() != null && !object.getImageItem().isEmpty()) {
            this.imagesToCopy = object.getImageItem();
            object.setImageItem(null);
        }
    }

    @Override
    public void postSave(Item object) {
        if (this.imagesToCopy != null) {
            itemService.copyImagesItem(this.imagesToCopy, object.getId());
        }
        this.imagesToCopy = null;
    }

    @GetMapping("/complete")
    public List<Item> complete(@RequestParam("query") String query,
                               @RequestParam("hasEstoque") Boolean hasEstoque) {
        return itemService.itemComplete(query, hasEstoque);
    }

    @PostMapping("upload-images")
    public void upload(@RequestParam("idItem") Long idItem,
                       MultipartHttpServletRequest images,
                       HttpServletRequest request) {
        if (images.getFile("anexos[]") != null) {
            itemService.saveImages(images, request, idItem);
        }
    }

    @GetMapping("imagens/{idItem}")
    public List<ItemImage> findAllImagesByItem(@PathVariable("idItem") Long idItem) {
        return itemService.getImagesItem(idItem);
    }

    @PostMapping("delete-image/{idItem}")
    public void deleteImageItem(@PathVariable("idItem") Long idItem,
                                @RequestBody ItemImage itemImage) {
        itemService.deleteImage(itemImage, idItem);
    }

    @Override
    public Page<Item> findAllPaged(int page, int size, String order, Boolean asc) {
        return super.findAllPaged(page, size, order, asc);
    }
}

package br.com.utfpr.gerenciamento.server.service.impl;

import br.com.utfpr.gerenciamento.server.model.Email;
import br.com.utfpr.gerenciamento.server.model.Item;
import br.com.utfpr.gerenciamento.server.model.ItemImage;
import br.com.utfpr.gerenciamento.server.repository.ItemImageRepository;
import br.com.utfpr.gerenciamento.server.repository.ItemRepository;
import br.com.utfpr.gerenciamento.server.service.EmailService;
import br.com.utfpr.gerenciamento.server.service.ItemService;
import br.com.utfpr.gerenciamento.server.service.RelatorioService;
import br.com.utfpr.gerenciamento.server.storage.ImageTypes;
import br.com.utfpr.gerenciamento.server.storage.StorageException;
import br.com.utfpr.gerenciamento.server.storage.StorageService;
import lombok.extern.slf4j.Slf4j;
import net.sf.jasperreports.engine.JasperExportManager;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.multipart.MultipartHttpServletRequest;

import jakarta.servlet.http.HttpServletRequest;
import java.io.*;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

@Slf4j
@Service
public class ItemServiceImpl extends CrudServiceImpl<Item, Long> implements ItemService {
    private final ItemRepository itemRepository;
    private final EmailService emailService;
    private final RelatorioService relatorioService;
    private final StorageService storageService;
    private final ItemImageRepository itemImageRepository;

    public ItemServiceImpl(ItemRepository itemRepository, EmailService emailService, RelatorioService relatorioService,
                           StorageService storageService, ItemImageRepository itemImageRepository) {
        this.itemRepository = itemRepository;
        this.emailService = emailService;
        this.relatorioService = relatorioService;
        this.storageService = storageService;
        this.itemImageRepository = itemImageRepository;
    }

    @Override
    protected JpaRepository<Item, Long> getRepository() {
        return itemRepository;
    }

    @Override
    @Transactional
    public List<Item> itemComplete(String query, Boolean hasEstoque) {
        BigDecimal zero = new BigDecimal(0);
        if ("".equalsIgnoreCase(query)) {
            if (hasEstoque) return itemRepository.findAllBySaldoIsGreaterThanOrderByNome(zero);
            else return itemRepository.findAllByOrderByNome();
        } else {
            if (hasEstoque) {
                return itemRepository
                        .findByNomeLikeIgnoreCaseAndSaldoIsGreaterThanOrderByNome("%" + query + "%", zero);
            } else return itemRepository.findByNomeLikeIgnoreCaseOrderByNome("%" + query + "%");
        }
    }

    @Override
    @Transactional(readOnly = true)
    public List<Item> findByGrupo(Long id) {
        return itemRepository.findByGrupoIdOrderByNome(id);
    }

    @Override
    @Transactional
    public void diminuiSaldoItem(Long idItem, BigDecimal qtde, boolean needValidationSaldo) {
        Item itemToSave = itemRepository.findById(idItem).get();
        if (!needValidationSaldo || this.saldoItemIsValid(itemToSave.getSaldo(), qtde)) {
            itemToSave.setSaldo(itemToSave.getSaldo().subtract(qtde));
            itemRepository.save(itemToSave);
        }
    }

    @Override
    @Transactional
    public void aumentaSaldoItem(Long idItem, BigDecimal qtde) {
        Item itemToSave = itemRepository.findById(idItem).get();
        itemToSave.setSaldo(itemToSave.getSaldo().add(qtde));
        itemRepository.save(itemToSave);
    }


    @Override
    @Transactional(readOnly = true)
    public BigDecimal getSaldoItem(Long idItem) {
        return itemRepository.findById(idItem).get().getSaldo();
    }

    @Override
    public Boolean saldoItemIsValid(BigDecimal saldoItem, BigDecimal qtdeVerificar) {
        if (saldoItem.compareTo(new BigDecimal(0)) <= 0) {
            throw new RuntimeException("Saldo menor ou igual a 0");
        } else if (saldoItem.compareTo(qtdeVerificar) < 0) {
            throw new RuntimeException("Saldo menor que a quantidade informada");
        } else {
            return true;
        }
    }

    @Override
    @Transactional
    public void saveImages(MultipartHttpServletRequest files,
                           HttpServletRequest request,
                           Long idItem) {
        Item item = this.findOne(idItem);
        var anexos = files.getFiles("anexos[]");
        List<ItemImage> list = new ArrayList<>();
        for (MultipartFile anexo : anexos) {
            String contentType = detectImageType(anexo);
            if (contentType == null) {
                log.warn("Arquivo '{}' ignorado: não é uma imagem aceita.", anexo.getOriginalFilename());
                continue;
            }
            String objectName = ImageTypes.newObjectName(contentType);
            try (InputStream content = anexo.getInputStream()) {
                storageService.put(objectName, content, anexo.getSize(), contentType);
            } catch (IOException e) {
                throw new StorageException("Falha ao ler o arquivo enviado.", e);
            }
            ItemImage image = new ItemImage();
            image.setContentType(contentType);
            image.setNameImage(objectName);
            image.setItem(item);
            list.add(image);
        }
        item.getImageItem().addAll(list);
        this.save(item);
    }

    @Override
    @Transactional(readOnly = true)
    public List<ItemImage> getImagesItem(Long idItem) {
        return this.findOne(idItem).getImageItem();
    }

    @Override
    @Transactional
    public void deleteImage(ItemImage image, Long idItem) {
        // Usa o registro do banco, não o nome enviado pelo cliente.
        ItemImage stored = itemImageRepository.findById(image.getId())
                .filter(i -> i.getItem() != null && idItem.equals(i.getItem().getId()))
                .orElseThrow(() -> new IllegalArgumentException("Imagem não pertence ao item."));
        // Only remove the file if the image is associated to one item.
        if (itemImageRepository.findItemImageByNameImage(stored.getNameImage()).size() == 1) {
            storageService.delete(stored.getNameImage());
        }
        Item i = this.findOne(idItem);
        i.getImageItem().removeIf(itemImage -> itemImage.getId().equals(image.getId()));
        this.save(i);
    }

    private static String detectImageType(MultipartFile file) {
        try (InputStream content = file.getInputStream()) {
            return ImageTypes.detect(content);
        } catch (IOException e) {
            log.warn("Não foi possível ler '{}': {}", file.getOriginalFilename(), e.getMessage());
            return null;
        }
    }

    @Override
    public void sendNotificationItensAtingiramQtdeMin() {
        if (itemRepository.countAllByQtdeMinimaIsLessThanSaldo() > 0) {
            try {
                byte[] report = JasperExportManager.exportReportToPdf(
                        relatorioService.generateReport(6L, null)
                );
                Email email = Email.builder()
                        .para("dainf.labs@gmail.com")
                        .de("dainf.labs@gmail.com")
                        .titulo("Notificação: Itens que atingiram o estoque mínimo")
                        .conteudo(emailService.buildTemplateEmail(null, "templateNotificacaoEstoqueMinimo")).build();
                email.addFile("itensAtingiramEstoqueMin.pdf", report);
                emailService.enviar(email);

            } catch (Exception ex) {
                ex.printStackTrace();
            }
        }
    }

    /**
     * This method is used when an item is duplicated, so the image array can also be transfered to the new item
     *
     * @param itemImages
     * @param id
     */
    @Override
    @Transactional
    public void copyImagesItem(List<ItemImage> itemImages, Long id) {
        var item = this.findOne(id);
        List<ItemImage> toReturn = new ArrayList<>();
        itemImages.stream().forEach(itemImage -> {
            ItemImage image = new ItemImage();
            image.setContentType(itemImage.getContentType());
            image.setNameImage(itemImage.getNameImage());
            image.setItem(item);
            toReturn.add(image);
        });
        item.setImageItem(toReturn);
        this.save(item);
    }

}

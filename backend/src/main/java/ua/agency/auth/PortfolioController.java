package ua.agency.auth;

import java.awt.image.BufferedImage;
import java.io.*;
import java.security.Principal;
import java.util.List;
import java.util.Map;
import javax.imageio.*;
import org.springframework.http.*;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

@RestController
public class PortfolioController {
    private final JdbcClient db;
    public PortfolioController(JdbcClient db) { this.db=db; }

    @GetMapping("/api/models/{model}/photos")
    public List<Map<String,Object>> photos(@PathVariable long model) {
        return db.sql("SELECT id,category FROM portfolio WHERE model_id=? ORDER BY id DESC").param(model).query().listOfRows();
    }
    @GetMapping("/api/me/photos")
    public List<Map<String,Object>> mine(Principal p) { return photos(ModelPortal.modelId(p.getName())); }

    @PostMapping("/api/me/photos")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void upload(@RequestParam MultipartFile photo,@RequestParam String category,Principal p) throws IOException {
        if(category.isBlank() || category.length()>80 || photo.isEmpty() || photo.getSize()>5_000_000)
            throw new IllegalArgumentException("Вкажіть категорію й зображення JPEG або PNG до 5 МБ.");
        try(var input=ImageIO.createImageInputStream(photo.getInputStream())) {
            var readers=ImageIO.getImageReaders(input);
            if(!readers.hasNext()) throw new IllegalArgumentException("Файл не є зображенням.");
            var reader=readers.next();
            try {
                if(!List.of("jpeg","png").contains(reader.getFormatName().toLowerCase()))
                    throw new IllegalArgumentException("Оберіть JPEG або PNG.");
                reader.setInput(input);
                if((long)reader.getWidth(0)*reader.getHeight(0)>20_000_000)
                    throw new IllegalArgumentException("Зображення перевищує 20 мегапікселів.");
                BufferedImage original=reader.read(0);
                double scale=Math.min(1,1400.0/Math.max(original.getWidth(),original.getHeight()));
                var image=new BufferedImage(Math.max(1,(int)(scale*original.getWidth())),Math.max(1,(int)(scale*original.getHeight())),BufferedImage.TYPE_INT_RGB);
                var g=image.createGraphics();
                try {g.setColor(java.awt.Color.WHITE);g.fillRect(0,0,image.getWidth(),image.getHeight());g.drawImage(original,0,0,image.getWidth(),image.getHeight(),null);}
                finally {g.dispose();}
                var bytes=new ByteArrayOutputStream();
                ImageIO.write(image,"jpeg",bytes);
                db.sql("INSERT INTO portfolio(model_id,category,photo) VALUES(?,?,?)")
                    .params(ModelPortal.modelId(p.getName()),category.trim(),bytes.toByteArray()).update();
            } finally { reader.dispose(); }
        } catch(javax.imageio.IIOException ex) { throw new IllegalArgumentException("Пошкоджене зображення."); }
    }
    @GetMapping(value="/api/models/{model}/photos/{photo}",produces=MediaType.IMAGE_JPEG_VALUE)
    public byte[] image(@PathVariable long model,@PathVariable long photo) {
        return db.sql("SELECT photo FROM portfolio WHERE id=? AND model_id=?").params(photo,model)
            .query((row,i)->row.getBytes(1)).optional().orElseThrow(()->new ResponseStatusException(HttpStatus.NOT_FOUND));
    }
    @GetMapping(value="/api/me/photos/{photo}",produces=MediaType.IMAGE_JPEG_VALUE)
    public byte[] myImage(@PathVariable long photo,Principal p) {return image(ModelPortal.modelId(p.getName()),photo);}
    @DeleteMapping("/api/me/photos/{photo}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void remove(@PathVariable long photo,Principal p) {
        db.sql("DELETE FROM portfolio WHERE id=? AND model_id=?").params(photo,ModelPortal.modelId(p.getName())).update();
    }
}

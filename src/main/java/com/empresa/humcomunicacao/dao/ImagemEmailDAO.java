package com.empresa.humcomunicacao.dao;

import java.util.List;

import com.empresa.humcomunicacao.model.ImagemEmail;

public class ImagemEmailDAO extends Dao {

    public static ImagemEmail buscar(String id) {
        return buscar(ImagemEmail.class, id);
    }

    public static List<ImagemEmail> recentes(int quantidade) {
        return ler(em -> em.createQuery("select new com.empresa.humcomunicacao.model.ImagemEmail(i.id, i.nome, i.tipo) "
                + "from ImagemEmail i order by i.dataCriacao desc", ImagemEmail.class)
                .setMaxResults(quantidade)
                .getResultList());
    }
}

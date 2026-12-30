package com.fixtura.backend.news;

import com.fixtura.backend.common.NotFoundException;

public class NewsNotFoundException extends NotFoundException {

    public NewsNotFoundException() {
        super("The news post does not exist");
    }
}

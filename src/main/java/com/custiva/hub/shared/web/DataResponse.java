package com.custiva.hub.shared.web;

import java.util.List;

public record DataResponse<T>(List<T> data) {
}

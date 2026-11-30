package com.pinkkila.backend.demo;

import com.pinkkila.backend.scheduling.GeoPoint;

/**
 * A real postal area with its approximate centre. Customers are placed around the centre with fictional street
 * names, so a postal code and a street never form a real address. The district name is only for reading the code.
 */
record PostalArea(String code, String city, String district, GeoPoint centre) {
}

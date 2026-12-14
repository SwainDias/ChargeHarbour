INSERT INTO stations (code, name, address, city, power_limit_kw, active) VALUES
    ('MUM-BKC', 'BKC Charge Harbour', 'Bandra Kurla Complex', 'Mumbai', 90, true),
    ('PUN-HJW', 'Hinjawadi Charge Harbour', 'Rajiv Gandhi Infotech Park', 'Pune', 140, true),
    ('MUM-POW', 'Powai Charge Harbour', 'Hiranandani Gardens', 'Mumbai', 44, true);

INSERT INTO chargers (station_id, code, connector, power_kw, price_per_kwh, status)
SELECT s.id, c.code, c.connector, c.power_kw, c.price_per_kwh, c.status
FROM stations s JOIN (VALUES
    ('MUM-BKC', 'BKC-01', 'CCS2', 60, 18.00, 'AVAILABLE'),
    ('MUM-BKC', 'BKC-02', 'CCS2', 60, 18.00, 'AVAILABLE'),
    ('MUM-BKC', 'BKC-03', 'TYPE2', 22, 12.00, 'AVAILABLE'),
    ('PUN-HJW', 'HJW-01', 'CCS2', 120, 20.00, 'AVAILABLE'),
    ('PUN-HJW', 'HJW-02', 'CHADEMO', 50, 17.50, 'MAINTENANCE'),
    ('MUM-POW', 'POW-01', 'TYPE2', 22, 12.00, 'AVAILABLE'),
    ('MUM-POW', 'POW-02', 'TYPE2', 22, 12.00, 'AVAILABLE')
) AS c(station_code, code, connector, power_kw, price_per_kwh, status)
ON s.code = c.station_code;

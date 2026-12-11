from app.dex import metric_first


def test_metric_goes_first():
    assert metric_first("8–10 in long (20–25 cm)") == "20–25 cm long (8–10 in)"
    assert metric_first("55–110 lb (25–50 kg)") == "25–50 kg (55–110 lb)"
    assert metric_first("1–2.5 lb (500–1,100 g)") == "500–1,100 g (1–2.5 lb)"
    assert metric_first("25 yards (23 m)") == "23 m (25 yards)"
    assert metric_first("Less than 1 oz (under 28 g)") == "Less than 28 g (1 oz)"
    assert metric_first("About 0.35 oz (10 g)") == "About 10 g (0.35 oz)"
    assert metric_first("under 0.1 oz (a few grams)") == "a few grams (under 0.1 oz)"
    assert metric_first("Males up to 13 ft (4 m), females up to 10 ft (3 m)") == "Males up to 4 m (13 ft), females up to 3 m (10 ft)"
    assert metric_first("22–29 in long (56–74 cm), wingspan about 40 in (102 cm)") == \
        "56–74 cm long (22–29 in), wingspan about 102 cm (40 in)"


def test_us_only_measures_get_worked_out():
    assert metric_first("3–4.5 ft long (95–135 cm), 2–2.5 ft tall at shoulder") == \
        "95–135 cm long (3–4.5 ft), 61–76 cm (2–2.5 ft) tall at shoulder"
    assert metric_first("about 6 ft wingspan") == "about 1.8 m (6 ft) wingspan"
    assert metric_first("females 900–1,800 lb") == "females 410–820 kg (900–1,800 lb)"


def test_irregular_text_is_left_alone():
    for text in ("3.5 in long (9 cm) with a 11–13 in wingspan (28–33 cm)", "Up to 7 in tall and 10 in across (18 x 25 cm)",
                 "Tiny", "", None):
        assert metric_first(text) == text

(ns bluegenes.components.search.resultrow
  (:require [re-frame.core :as re-frame :refer [subscribe dispatch]]
            [oops.core :refer [ocall oget]]
            [bluegenes.route :as route]
            [bluegenes.utils :refer [highlight-substring]]
            [imcljs.path :as im-path]
            [clojure.string :as str]))

(defn result-selection-control
  "UI control suggesting to the user that there is only one result selectable at any one time; there's no actual form functionality here."
  [result]
  (let [selected? @(subscribe [:search/am-i-selected? result])]
    [:input {:type "checkbox"
             :on-change (fn [e]
                          (if (oget e :target :checked)
                            (dispatch [:search/select-result result])
                            (dispatch [:search/deselect-result result])))
             ;; on-change is the React idiomatic way to handle interaction, but
             ;; for some reason calling stopPropagation in there doesn't work!
             :on-click #(ocall % :stopPropagation)
             :checked selected?
             :name "keyword-search"}]))

(defn- field-label
  "Readable label for a summary field path: \"Organism > Short Name\" becomes \"Organism\"."
  [model path]
  (let [parts (drop 1 (im-path/display-name model path))]
    (if (and (> (count parts) 1) (#{"Short Name" "Name"} (last parts)))
      (str/join " " (butlast parts))
      (str/join " " parts))))

(defn row-structure
  "Shared frame of a result row: optional checkbox, type badge, then `contents`."
  [row-data contents]
  (let [{:keys [id type] :as result} (:result row-data)
        category-filter? (subscribe [:search/category-filter?])
        selected?        (subscribe [:search/am-i-selected? id])]
    [:div.result
     {:on-click #(dispatch [::route/navigate ::route/report {:type type :id id}])
      :class (when @selected? "selected")}
     (when @category-filter?
       [result-selection-control result])
     [:span.result-type {:class (str "type-" type)} type]
     [contents]]))

(defn result-row [row-data]
  [row-structure row-data
   (fn []
     (let [model @(subscribe [:current-model])
           summary-fields @(subscribe [:current-summary-fields])
           {:keys [fields type]} (:result row-data)
           result-fields (into {}
                               (map (fn [[k v]] [(str type "." (name k)) v]))
                               fields)]
       (into [:dl.details]
             (keep (fn [path]
                     (when-let [v (some-> (get result-fields path) str not-empty)]
                       (let [label (field-label model path)]
                         [:div.field {:class [(when (= label "Organism") "organism")
                                              (cond (> (count v) 80) "full"
                                                    (> (count v) 28) "wide")]}
                          [:dt label]
                          (into [:dd]
                                (highlight-substring v (:search-term row-data) :searchterm))]))))
             (get summary-fields (keyword type)))))])

package com.epam.healenium.model;

import com.epam.healenium.treecomparing.Node;
import com.epam.healenium.treecomparing.Scored;
import com.epam.healenium.verify.IdentityCheck;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.ToString;
import lombok.experimental.Accessors;

import java.util.ArrayList;
import java.util.List;

@Data
@Accessors(chain = true)
@NoArgsConstructor
public class HealingResult {

    private List<Node> paths;
    private List<Scored<Node>> targetNodes;
    private List<HealingCandidateDto> allHealingCandidates;
    private List<HealedElement> healedElements = new ArrayList<>();
    @ToString.Exclude
    private MetricsDto metricsDto;
    @ToString.Exclude
    private byte[] screenshot;
    // set only when heal-verify is report or strict
    private IdentityCheck identityCheck;
}
